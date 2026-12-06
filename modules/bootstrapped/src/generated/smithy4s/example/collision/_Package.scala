package smithy4s.example.collision

import smithy4s.Hints
import smithy4s.Schema
import smithy4s.ShapeId
import smithy4s.ShapeTag
import smithy4s.schema.Schema.int
import smithy4s.schema.Schema.struct

final case class _Package(_class: Option[Int] = None)

object _Package extends ShapeTag.Companion[_Package] {
  val id: ShapeId = ShapeId("smithy4s.example.collision", "Package")

  val hints: Hints = Hints.empty

  // constructor using the original order from the spec
  private def make(_class: Option[Int]): _Package = _Package(_class)

  implicit val schema: Schema[_Package] = struct[_Package](
    int.optional[_Package]("class", _._class),
  )(make).withId(id).addHints(hints)
}
