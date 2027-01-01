/*
 *  Copyright 2021-2027 Disney Streaming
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

final class StructurePatternSpec extends munit.FunSuite {
  import TestUtils._

  private def pair(name: String) =
    s"""|structure $name {
        |  @required
        |  a: String
        |  @required
        |  b: Integer
        |}
        |""".stripMargin

  private def pairString(metadata: String, target: String, shapes: String) =
    s"""|$$version: "2"
        |
        |$metadata
        |
        |namespace test
        |
        |use alloy#structurePattern
        |
        |@structurePattern(pattern: "{a}-{b}", target: $target)
        |string PairString
        |
        |$shapes
        |""".stripMargin

  private def refinementLine(code: String): String =
    code.linesIterator.find(_.contains("val underlyingSchema")).getOrElse(code)

  test("a structurePattern target follows its namespace's package mapping") {
    val mapping =
      """metadata smithy4sCodegen = { packageMappings: { "test": "other.pkg" } }"""
    val code = generateScalaCode(pairString(mapping, "Pair", pair("Pair")))(
      "other.pkg.PairString"
    )
    assert(code.contains("object PairString extends Newtype[Pair]"), code)
    assert(
      refinementLine(code).contains(
        "val underlyingSchema: Schema[Pair] = string.refined[Pair]("
      ),
      code
    )
  }

  test(
    "a structurePattern target in another namespace is imported from its mapped package"
  ) {
    val mapping =
      """metadata smithy4sCodegen = { packageMappings: { "shapes": "other.shapes" } }"""
    val shapes = s"""|$$version: "2"
                     |
                     |namespace shapes
                     |
                     |${pair("Pair")}""".stripMargin
    val code =
      generateScalaCode(pairString(mapping, "shapes#Pair", ""), shapes)(
        "test.PairString"
      )
    assert(code.contains("import other.shapes.Pair"), code)
    assert(refinementLine(code).contains("string.refined[Pair]("), code)
  }

  test("a structurePattern target takes the package prefix") {
    val prefix =
      """metadata smithy4sCodegen = { packagePrefix: "gen" }"""
    val shapes = s"""|$$version: "2"
                     |
                     |namespace shapes
                     |
                     |${pair("Pair")}""".stripMargin
    val code =
      generateScalaCode(pairString(prefix, "shapes#Pair", ""), shapes)(
        "gen.test.PairString"
      )
    assert(code.contains("import gen.shapes.Pair"), code)
    assert(refinementLine(code).contains("string.refined[Pair]("), code)
  }

  test(
    "a structurePattern target takes the capitalised name its class is generated with"
  ) {
    val code = generateScalaCode(pairString("", "pair", pair("pair")))(
      "test.PairString"
    )
    assert(code.contains("object PairString extends Newtype[Pair]"), code)
    assert(refinementLine(code).contains("string.refined[Pair]("), code)
  }
}
