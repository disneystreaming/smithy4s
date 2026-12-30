package smithy4s.example

import smithy4s.Hints
import smithy4s.Newtype
import smithy4s.Schema
import smithy4s.ShapeId
import smithy4s.internals.StructurePatternRefinementProvider._
import smithy4s.schema.Schema.bijection
import smithy4s.schema.Schema.string

object LowercaseTargetPattern extends Newtype[LowercasePatternTarget] {
  val id: ShapeId = ShapeId("smithy4s.example", "LowercaseTargetPattern")
  val hints: Hints = Hints(
    Hints.dynamic(ShapeId("alloy", "structurePattern"), smithy4s.Document.obj("pattern" -> smithy4s.Document.fromString("{one}-{two}"), "target" -> smithy4s.Document.fromString("smithy4s.example#lowercasePatternTarget"))),
  )
  val underlyingSchema: Schema[LowercasePatternTarget] = string.refined[LowercasePatternTarget](alloy.StructurePattern(pattern = "{one}-{two}", target = smithy4s.ShapeId(namespace = "smithy4s.example", name = "lowercasePatternTarget"))).withId(id).addHints(hints)
  implicit val schema: Schema[LowercaseTargetPattern] = bijection(underlyingSchema, asBijection)
}
