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

package smithy4s.codegen.mill

import coursier.maven.MavenRepository
import mill._
import mill.api.JarManifest
import mill.api.PathRef
import mill.define.Target
import mill.scalalib._
import smithy4s.codegen.BuildInfo
import smithy4s.codegen.CodegenArgs
import smithy4s.codegen.FileType
import smithy4s.codegen.SMITHY4S_DEPENDENCIES
import smithy4s.codegen.{Codegen => Smithy4s}

import scala.annotation.nowarn
import scala.util.Success
import scala.util.Try

trait Smithy4sModuleCommon extends ScalaModule {

  val AWS = smithy4s.codegen.AwsSpecs

  /** Input directory for .smithy files */
  def smithy4sInputDirs: Target[Seq[PathRef]]

  def smithy4sOutputDir: T[PathRef] = T {
    PathRef(T.ctx().dest / "scala")
  }

  def smithy4sResourceOutputDir: T[PathRef] = T {
    PathRef(T.ctx().dest / "resources")
  }

  def smithy4sGeneratedSmithyMetadataFile: T[PathRef] = T {
    PathRef(T.ctx().dest / "smithy" / "generated-metadata.smithy")
  }

  def generateOpenApiSpecs: T[Boolean] = true

  def smithyBuild: T[Option[PathRef]] = None

  @deprecated(
    "Use the `smithy4sCodegen` Smithy metadata key with `allowedNamespaces` instead. See the Package Remapping documentation.",
    "0.19.5"
  )
  def smithy4sAllowedNamespaces: T[Option[Set[String]]] = None

  @deprecated(
    "Use the `smithy4sCodegen` Smithy metadata key with `excludedNamespaces` instead. See the Package Remapping documentation.",
    "0.19.5"
  )
  def smithy4sExcludedNamespaces: T[Option[Set[String]]] = None

  def smithy4sDefaultIvyDeps: T[Agg[Dep]] = Agg(
    ivy"${BuildInfo.alloyOrg}:alloy-core:${BuildInfo.alloyVersion}"
  )

  def smithy4sIvyDeps: T[Agg[Dep]] = T { Agg.empty[Dep] }

  def smithy4sAllDeps: T[Agg[Dep]] = T {
    smithy4sDefaultIvyDeps() ++ smithy4sIvyDeps()
  }

  @nowarn("cat=deprecation")
  override def manifest: T[JarManifest] = T {
    val m = super.manifest()
    val deps = smithy4sIvyDeps().iterator.toList.flatMap {
      Smithy4sModule.depIdEncode
    }
    if (deps.nonEmpty) {
      m.add(SMITHY4S_DEPENDENCIES -> deps.mkString(","))
    } else m
  }

  def smithy4sInternalDependenciesAsJars: T[List[PathRef]] = T {
    T.traverse(moduleDeps)(_.jar)
      .map(_.toList.map(_.path).map(PathRef(_)))
  }

  def smithy4sModelTransformers: T[List[String]] = List.empty[String]

  def smithy4sRepositories: T[List[String]] = repositoriesTask().toList
    .collect { case repository: MavenRepository =>
      repository.root
    }

  /** Whether coursier's default repositories (e.g. Maven Central, ivy2Local) should
   *  be queried when resolving codegen dependencies, in addition to those declared
   *  via Mill's `repositoriesTask`. Defaults to `true` for backwards compatibility.
   */
  def smithy4sAllowDefaultRepositories: T[Boolean] = true

  def smithy4sVersion: T[String] = BuildInfo.version
  def smithy4sSmithyLibrary: T[Boolean] = true

  def smithy4sTransitiveIvyDeps: T[Agg[Dep]] = T {
    smithy4sAllDeps() ++ T
      .traverse(moduleDeps) {
        case m: Smithy4sModule => m.smithy4sTransitiveIvyDeps
        case _                 => T.task(mill.api.Result.create(Agg.empty))
      }()
      .flatten
  }

  def smithy4sExternallyTrackedIvyDeps: T[Agg[Dep]]

  def smithy4sAwsSpecsVersion: T[String] = T {
    AWS.bomVersion
  }

  def smithy4sAwsSpecs: T[Seq[String]] = T {
    Seq.empty[String]
  }

  def smithy4sAwsSpecEntries: T[Seq[(String, String)]] = T {
    Seq.empty[(String, String)]
  }

  def smithy4sAwsSpecDependencies: T[Agg[Dep]] = T {
    val org = AWS.org
    val version = smithy4sAwsSpecsVersion()
    val fromEntries = smithy4sAwsSpecEntries().map { case (name, v) =>
      ivy"$org:$name:$v"
    }
    val fromLegacy = smithy4sAwsSpecs().map { name => ivy"$org:$name:$version" }
    fromEntries ++ fromLegacy
  }

  @nowarn("cat=deprecation")
  def smithy4sAllExternalDependencies: T[Agg[BoundDep]] = T {
    val bind = bindDependency()
    transitiveIvyDeps() ++
      smithy4sTransitiveIvyDeps().map(bind) ++
      smithy4sExternallyTrackedIvyDeps().map(bind) ++
      smithy4sAwsSpecDependencies().map(bind)
  }

  def smithy4sResolvedAllExternalDependencies: T[Agg[PathRef]] = T {
    resolveDeps(T.task {
      smithy4sAllExternalDependencies()
    })()
  }

  def smithy4sAllDependenciesAsJars: T[Agg[PathRef]] = T {
    smithy4sInternalDependenciesAsJars() ++
      smithy4sResolvedAllExternalDependencies()
  }

  def smithy4sWildcardArgument: T[String] = T {
    // This logic configures the default wildcard argument based on the scala version and scalac options
    // In the following scenarios we use "?" instead of "_"
    // 1. Scala version >= 3.1 ("_" is deprecated in 3.1 and becomes an error in 3.2)
    // 2. Scala version is 3 and "-source:future" or "-source future" are in scalac options
    // 3. Scala version is 2.13.5+ and "-P:kind-projector:underscore-placeholders" are in scalac options
    // 4. Scala version is 2.12.14+ and "-P:kind-projector:underscore-placeholders" are in scalac options
    val version = scalaVersion()
    val majorVersion = version.takeWhile(_ != '.')
    val minorVersion =
      version.drop(majorVersion.length + 1).takeWhile(_ != '.')
    val patchVersion =
      version.drop(majorVersion.length + minorVersion.length + 2)

    val options = scalacOptions()

    def scalaOptionsContainsSourceFuture() = {
      options.contains("-source:future") || options
        .sliding(2, 1)
        .contains(Seq("-source", "future"))
    }
    def scalaOptionsContainsKindProjectorPlaceholders() =
      options.contains("-P:kind-projector:underscore-placeholders")

    (
      Try(majorVersion.toInt),
      Try(minorVersion.toInt),
      Try(patchVersion.toInt)
    ) match {
      case (Success(3), Success(minorVersion), _) if minorVersion >= 1 => "?"
      case (Success(3), _, _) if scalaOptionsContainsSourceFuture()    => "?"
      case (Success(2), Success(13), Success(patchVersion))
          if patchVersion >= 5 && scalaOptionsContainsKindProjectorPlaceholders() =>
        "?"
      case (Success(2), Success(12), Success(patchVersion))
          if patchVersion >= 14 && scalaOptionsContainsKindProjectorPlaceholders() =>
        "?"
      case _ => "_"
    }
  }

  def smithy4sGeneratedSmithyFiles: Sources = T.sources {
    val file = smithy4sGeneratedSmithyMetadataFile().path
    val wildcardArg = smithy4sWildcardArgument()
    os.remove(file)
    os.write(
      file,
      s"""$$version: "2"
         |metadata smithy4sWildcardArgument = "$wildcardArg"
         |""".stripMargin,
      createFolders = true
    )
    Seq(PathRef(file))
  }

  @nowarn("cat=deprecation")
  def smithy4sCodegen: T[(PathRef, PathRef)] = T {

    val specFiles = (smithy4sGeneratedSmithyFiles() ++ smithy4sInputDirs())
      .map(_.path)
      .filter(os.exists(_))
      .toList

    val scalaOutput = smithy4sOutputDir().path
    val resourcesOutput = smithy4sResourceOutputDir().path

    val skipResources: Set[FileType] =
      if (smithy4sSmithyLibrary()) Set.empty
      else Set(FileType.Resource)

    val skipOpenApi: Set[FileType] =
      if (generateOpenApiSpecs()) Set.empty
      else Set(FileType.Openapi)

    val skipSet = skipResources ++ skipOpenApi

    val smithyBuildFile = smithyBuild().map(_.path)

    val allLocalJars =
      smithy4sAllDependenciesAsJars()
        .map(_.path)
        .iterator
        .to(List)

    val args = CodegenArgs(
      specs = specFiles,
      output = scalaOutput,
      resourceOutput = resourcesOutput,
      skip = skipSet,
      discoverModels = false,
      allowedNS = smithy4sAllowedNamespaces(),
      excludedNS = smithy4sExcludedNamespaces(),
      repositories = smithy4sRepositories(),
      dependencies = List.empty,
      transformers = smithy4sModelTransformers(),
      localJars = allLocalJars,
      smithyBuild = smithyBuildFile,
      allowDefaultRepositories = smithy4sAllowDefaultRepositories(),
      targetScalaVersion = Some(scalaVersion())
    )

    Smithy4s.generateToDisk(args)
    (PathRef(scalaOutput), PathRef(resourcesOutput))
  }

  override def generatedSources: T[Seq[PathRef]] = T {
    val (scalaOutput, _) = smithy4sCodegen()
    scalaOutput +: super.generatedSources()
  }

  def generatedResources: T[PathRef] = T {
    smithy4sCodegen()
    smithy4sResourceOutputDir()
  }

  override def localClasspath = super.localClasspath() :+ generatedResources()
}
