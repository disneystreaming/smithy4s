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

package smithy4s

import munit._
import smithy.api.Length

class LengthConstraintSpec extends FunSuite {

  // U+1F480, two UTF-16 chars
  private val skull = "\uD83D\uDC80"

  private def check(length: Length, value: String): Either[String, String] =
    RefinementProvider.stringLengthConstraint.make(length).apply(value)

  test("a string is measured in Unicode scalar values, not UTF-16 chars") {
    val twoSkulls = skull * 2
    assertEquals(twoSkulls.length, 4)
    assertEquals(
      check(Length(min = None, max = Some(1L)), twoSkulls),
      Left("length required to be <= 1, but was 2")
    )
    assertEquals(
      check(Length(min = None, max = Some(2L)), twoSkulls),
      Right(twoSkulls)
    )
  }

  test("characters inside and outside the BMP count as one each") {
    val mixed = "a" + skull + "b"
    assertEquals(
      check(Length(min = Some(4L), max = None), mixed),
      Left("length required to be >= 4, but was 3")
    )
    assertEquals(
      check(Length(min = Some(3L), max = Some(3L)), mixed),
      Right(mixed)
    )
  }

  test("a string inside the BMP is measured as before") {
    assertEquals(
      check(Length(min = Some(1L), max = Some(3L)), "abcd"),
      Left("length required to be >= 1 and <= 3, but was 4")
    )
    assertEquals(
      check(Length(min = Some(1L), max = Some(3L)), "abc"),
      Right("abc")
    )
  }

  test("the empty string has length 0") {
    assertEquals(
      check(Length(min = Some(1L), max = None), ""),
      Left("length required to be >= 1, but was 0")
    )
  }

  test("an unpaired surrogate is not counted") {
    def lengthOf(value: String) =
      check(Length(min = Some(9L), max = None), value)
    def was(n: Int) = Left(s"length required to be >= 9, but was $n")
    assertEquals(lengthOf("\uD83D"), was(0))
    assertEquals(lengthOf("\uDC80"), was(0))
    assertEquals(lengthOf("\uDC80\uD83D"), was(0))
    assertEquals(lengthOf("a\uD83Db"), was(2))
    assertEquals(lengthOf(skull), was(1))
  }

  test("an enum value is measured in Unicode scalar values") {
    val refinement = RefinementProvider.enumLengthConstraint[Skulls]
    assertEquals(
      refinement.make(Length(min = None, max = Some(1L))).apply(Skulls.SKULLS),
      Left("length required to be <= 1, but was 2")
    )
    assertEquals(
      refinement.make(Length(min = None, max = Some(2L))).apply(Skulls.SKULLS),
      Right(Skulls.SKULLS: Skulls)
    )
  }

  sealed abstract class Skulls extends Enumeration.Value {
    type EnumType = Skulls
    val name: String = "SKULLS"
    val stringValue: String = skull * 2
    val intValue: Int = 0
    val hints: Hints = Hints.empty
    def enumeration: Enumeration[Skulls] = Skulls
  }
  object Skulls extends Enumeration[Skulls] {
    case object SKULLS extends Skulls
    val id: ShapeId = ShapeId("test", "Skulls")
    val hints: Hints = Hints.empty
    val values: List[Skulls] = List(SKULLS)
    val schema: Schema[Skulls] = Schema.stringEnumeration(values)
  }
}
