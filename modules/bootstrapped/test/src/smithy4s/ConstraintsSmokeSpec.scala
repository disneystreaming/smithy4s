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
import smithy4s.example.ConstrainedList
import smithy4s.example.ConstrainedMap
import smithy4s.example.OpenShapeConstrainedCard
import smithy4s.example.OpenShapeConstrainedLetters
import smithy4s.example.ShapeConstrainedCard
import smithy4s.example.ShapeConstrainedLetters

class ConstraintsSmokeSpec extends FunSuite {

  test("list members with length trait are rendered as length refinements") {
    matches(ConstrainedList.schema) {
      case Schema.BijectionSchema(
            Schema.CollectionSchema(
              _,
              _,
              _,
              refinement
            ),
            _
          ) =>
        isLengthRefinement(refinement)(min = 1, max = 11)
    }
  }

  test("map with length traits are rendered as length refinements") {
    matches(ConstrainedMap.schema) {
      case bijectionSchema: Schema.BijectionSchema[_, _] =>
        matches(bijectionSchema.underlying) {
          case Schema.MapSchema(
                _,
                _,
                _,
                keySchema,
                valueSchema
              ) =>
            isLengthRefinement(keySchema)(min = 2, max = 12)
            isLengthRefinement(valueSchema)(min = 3, max = 13)
        }
    }
  }

  test("enum shape constraints are rendered as refinements") {
    val stringConstraints = collectConstraints(ShapeConstrainedLetters.schema)
    assert(stringConstraints.exists {
      case (_, length: smithy.api.Length) => length.min.contains(2L)
      case _                              => false
    })
    assert(stringConstraints.exists { case (id, _) =>
      id == ShapeId("smithy.api", "pattern")
    })

    val intConstraints = collectConstraints(ShapeConstrainedCard.schema)
    assert(intConstraints.exists {
      case (_, range: smithy.api.Range) => range.min.contains(BigDecimal(2))
      case _                            => false
    })
  }

  test(
    "open enum shape constraints are enforced when decoding unknown values"
  ) {
    val stringDecoder = Document.Decoder.fromSchema(
      OpenShapeConstrainedLetters.schema
    )
    assert(stringDecoder.decode(Document.fromString("A")).isLeft)
    assert(stringDecoder.decode(Document.fromString("AB")).isRight)

    val intDecoder =
      Document.Decoder.fromSchema(OpenShapeConstrainedCard.schema)
    assert(intDecoder.decode(Document.fromInt(1)).isLeft)
    assert(intDecoder.decode(Document.fromInt(3)).isRight)
  }

  private def collectConstraints(schema: Schema[_]): List[(ShapeId, Any)] =
    schema match {
      case Schema.RefinementSchema(underlying, refinement) =>
        (refinement.tag.id -> refinement.constraint) :: collectConstraints(
          underlying
        )
      case _ => Nil
    }

  private def isLengthRefinement(
      schema: Schema[_]
  )(min: Long, max: Long): Unit = matches(schema) {
    case Schema.RefinementSchema(_, refinement) =>
      matches(refinement.constraint) { case lengthRef: smithy.api.Length =>
        assertEquals(lengthRef.min, Some(min))
        assertEquals(lengthRef.max, Some(max))
      }
  }

  private def matches[A](value: A)(f: PartialFunction[A, Unit]): Unit = {
    if (f.isDefinedAt(value)) f(value)
    else fail(s"Value did not match: $value")
  }

}
