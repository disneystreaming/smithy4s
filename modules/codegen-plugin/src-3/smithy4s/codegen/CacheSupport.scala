/*
 *  Copyright 2021-2026 Disney Streaming
 *
 *  Licensed under the Tomorrow Open Source Technology License, Version 1.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *     https://disneystreaming.github.io/TOST-1.0.txt
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package smithy4s.codegen

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path, Paths}
import java.security.MessageDigest
import java.util.Base64
import sbt._
import sbt.Keys._
import xsbti.{FileConverter, HashedVirtualFileRef, VirtualFileRef}

private[codegen] object CacheSupport {

  // A reference relative to one of sbt's `rootPaths`, e.g. `${BASE}/foo/bar`
  private val MappedId = """\$\{(\w+)\}/(.*)""".r

  /** Replaces `destination` with a fully written temporary sibling file instead
    * of writing into it in place.
    *
    * sbt 2's disk cache can replace declared outputs with symlinks into its shared
    * content-addressed store, both after restoring a hit and after storing newly
    * generated outputs. Writing through such a link modifies the stored blob and
    * can corrupt older cache entries (A -> B -> A then restores B), see
    * https://github.com/sbt/sbt/issues/9826. Replacing the destination swaps the
    * link itself, and a failing callback leaves the previous output untouched.
    *
    * The temporary file only exists inside the callback: never declare or return
    * it, only the installed destination.
    */
  def writeOutput[A](destination: File)(write: File => A): Unit = {
    IO.writeFileAtomically(destination)(write)
    ()
  }

  /** A reference to a file, relative to one of sbt's `rootPaths` if it is below
    * one (e.g. `${BASE}/src/main/smithy/foo.smithy`), absolute otherwise.
    */
  def fileRef(file: Path, converter: FileConverter): VirtualFileRef =
    VirtualFileRef.of(
      converter.toVirtualFile(file.toAbsolutePath.normalize()).id
    )

  /** Same as `fileRef`, for a directory, which doesn't have to exist.
    *
    * The converter lists all the files below a directory, which is wasteful (the
    * directory can be the root of the build), so this converts a child instead.
    * The trailing slash stays, as `${BASE}` alone can't be converted back.
    */
  def directoryRef(directory: Path, converter: FileConverter): VirtualFileRef =
    VirtualFileRef.of(
      fileRef(directory.resolve("_"), converter).id.stripSuffix("_")
    )

  /** The native output root and the staging directory of an action. Both are part
    * of the action's cache key, hence the references instead of paths.
    */
  def layout(config: Configuration, action: String) = Def.uncachedTask {
    val converter = fileConverter.value
    val root = directoryRef(rootOutputDirectory.value, converter)
    // Isolates the staging directories of different projects.
    val project = MessageDigest
      .getInstance("SHA-256")
      .digest(
        directoryRef(baseDirectory.value.toPath, converter).id
          .getBytes(StandardCharsets.UTF_8)
      )
      .map(b => f"${b & 0xff}%02x")
      .mkString
    val staging = Seq(
      "smithy4s-cache",
      project,
      config.name,
      scalaVersion.value,
      action
    ).mkString(root.id, "/", "/")
    (root, VirtualFileRef.of(staging))
  }

  /** sbt 2 only stores declared outputs beneath rootOutputDirectory, but Smithy4s
    * destinations can be anywhere (e.g. baseDirectory / "smithy_output").
    *
    * Outputs outside the root are therefore generated into a staging tree under
    * it, and only that tree is declared to sbt. The staged path reversibly
    * encodes the reference to the destination, so the declared references
    * identify the final files without a manifest or a directory scan:
    *
    *   - `${BASE}/a/b` is staged as `mapped/BASE/a/b`. It doesn't contain the
    *     absolute destination, because the cache entry can be restored in another
    *     checkout, which has to write to its own directories.
    *   - `/a/b`, outside of sbt's `rootPaths`, is staged as `absolute/<root>/a/b`,
    *     where `<root>` is the URL-safe Base64 filesystem root.
    *
    * `materialize` maps the references back to the final destinations and copies
    * only missing or content-different files. A cache hit thereby repairs deleted
    * or damaged outputs without regenerating, and leaves up-to-date files, and
    * their modification times, alone.
    */
  final case class OutputPaths(
      root: VirtualFileRef,
      staging: VirtualFileRef,
      converter: FileConverter
  ) {
    private val rootPath = toPath(root)
    private val stagingPath = toPath(staging)

    private def toPath(ref: VirtualFileRef): Path =
      converter.toPath(ref).toAbsolutePath.normalize()

    def nativePath(destination: Path): Path = {
      val path = destination.toAbsolutePath.normalize()
      if (path.startsWith(rootPath)) path
      else
        fileRef(path, converter).id match {
          case MappedId(key, relative) =>
            stagingPath.resolve("mapped").resolve(key).resolve(relative)
          case _ =>
            val filesystemRoot = path.getRoot
            val encodedRoot = Base64.getUrlEncoder
              .withoutPadding()
              .encodeToString(
                filesystemRoot.toString.getBytes(StandardCharsets.UTF_8)
              )
            stagingPath
              .resolve("absolute")
              .resolve(encodedRoot)
              .resolve(filesystemRoot.relativize(path))
        }
    }

    private def finalPath(path: Path): Path =
      if (!path.startsWith(stagingPath)) path
      else {
        val staged = stagingPath.relativize(path)
        val encodedRoot = staged.getName(1).toString
        val relative = staged.subpath(2, staged.getNameCount)
        if (staged.getName(0).toString == "mapped")
          toPath(
            VirtualFileRef.of(
              s"$${$encodedRoot}/" + relative.toString.replace('\\', '/')
            )
          )
        else
          Paths
            .get(
              new String(
                Base64.getUrlDecoder.decode(encodedRoot),
                StandardCharsets.UTF_8
              )
            )
            .resolve(relative)
      }

    // Missing, non-regular or differently sized destinations are rejected
    // without reading; otherwise the files are compared without loading either
    // one fully into memory.
    private def sameContent(source: Path, destination: Path): Boolean =
      Files.isRegularFile(destination) &&
        Files.size(source) == Files.size(destination) &&
        Files.mismatch(source, destination) == -1L

    def materialize(outputs: Seq[HashedVirtualFileRef]): Seq[File] =
      outputs.map { ref =>
        val source = toPath(ref)
        val destination = finalPath(source)
        if (source != destination && !sameContent(source, destination)) {
          writeOutput(destination.toFile) { temporary =>
            Files.copy(
              source,
              temporary.toPath,
              java.nio.file.StandardCopyOption.REPLACE_EXISTING
            )
            // The copy inherits the source's mode; sbt 2.1+ stores blobs read-only.
            temporary.setWritable(true)
          }
        }
        destination.toFile
      }
  }
}
