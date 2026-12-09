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

package smithy4s.codegen.internals

import munit._
import smithy4s.codegen.CodegenEntry

final class SmithyResourcesSpec extends FunSuite {
  test("produce smithy4s metadata files") {
    val resDir = os.temp.dir()

    val paths = SmithyResources.produce(
      resDir,
      List(
        os.Path(
          "/Users/David.Francoeur/workspace/dev/smithy4s/sampleSpecs/greet.smithy"
        )
      ),
      List("smithy4s.example.greet")
    )
    assertEquals(
      paths.map(_.toPath.relativeTo(resDir)),
      List(
        os.RelPath("META-INF/smithy/greet.smithy"),
        os.RelPath("META-INF/smithy/manifest"),
        os.RelPath("META-INF/smithy/smithy4s.tracking.smithy")
      )
    )
  }

  test("manifest lists the smithy files of a directory in a stable order") {
    val specDir = os.temp.dir()
    // Created out of order, so the filesystem's listing order is unlikely to be the sorted one.
    List("zeta", "alpha", "mu", "beta", "omega", "delta").foreach { name =>
      os.write(specDir / s"$name.smithy", "$version: \"2\"\n")
    }

    val manifest = SmithyResources
      .produce(os.temp.dir(), List(specDir), List("smithy4s.example"))
      .collectFirst {
        case CodegenEntry.FromMemory(path, content)
            if path.last == "manifest" =>
          content
      }

    assertEquals(
      manifest,
      Some(
        List(
          "smithy4s.tracking.smithy",
          "alpha.smithy",
          "beta.smithy",
          "delta.smithy",
          "mu.smithy",
          "omega.smithy",
          "zeta.smithy"
        ).mkString(System.lineSeparator())
      )
    )
  }
}
