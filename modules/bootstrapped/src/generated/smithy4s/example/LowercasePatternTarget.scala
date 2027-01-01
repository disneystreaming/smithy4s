package smithy4s.example

import smithy4s.Hints
import smithy4s.Schema
import smithy4s.ShapeId
import smithy4s.ShapeTag
import smithy4s.schema.Schema.int
import smithy4s.schema.Schema.string
import smithy4s.schema.Schema.struct

final case class LowercasePatternTarget(one: String, two: Int)

object LowercasePatternTarget extends ShapeTag.Companion[LowercasePatternTarget] {
  val id: ShapeId = ShapeId("smithy4s.example", "lowercasePatternTarget")

  val hints: Hints = Hints.empty

  // constructor using the original order from the spec
  private def make(one: String, two: Int): LowercasePatternTarget = LowercasePatternTarget(one, two)

  implicit val schema: Schema[LowercasePatternTarget] = struct[LowercasePatternTarget](
    string.required[LowercasePatternTarget]("one", _.one),
    int.required[LowercasePatternTarget]("two", _.two),
  )(make).withId(id).addHints(hints)
}
