package smithy4s.example.collision

import smithy4s.Hints
import smithy4s.Schema
import smithy4s.ShapeId
import smithy4s.ShapeTag
import smithy4s.schema.Schema.recursive
import smithy4s.schema.Schema.struct

final case class ReservedKeywordStructTrait(_implicit: String, _package: Option[_Package] = None)

object ReservedKeywordStructTrait extends ShapeTag.Companion[ReservedKeywordStructTrait] {
  val id: ShapeId = ShapeId("smithy4s.example.collision", "reservedKeywordStructTrait")

  val hints: Hints = Hints(
    Hints.dynamic(ShapeId("smithy.api", "trait"), smithy4s.Document.obj()),
  )

  // constructor using the original order from the spec
  private def make(_implicit: String, _package: Option[_Package]): ReservedKeywordStructTrait = ReservedKeywordStructTrait(_implicit, _package)

  implicit val schema: Schema[ReservedKeywordStructTrait] = recursive(struct[ReservedKeywordStructTrait](
    String.schema.required[ReservedKeywordStructTrait]("implicit", _._implicit),
    _Package.schema.optional[ReservedKeywordStructTrait]("package", _._package),
  )(make).withId(id).addHints(hints))
}
