package smithy4s.example

import smithy4s.Hints
import smithy4s.Schema
import smithy4s.ShapeId
import smithy4s.ShapeTag
import smithy4s.schema.Schema.int
import smithy4s.schema.Schema.string
import smithy4s.schema.Schema.struct

final case class ProductCollision(_productArity: Int, _productElementNames: String, _productIterator: String, _productPrefix: String)

object ProductCollision extends ShapeTag.Companion[ProductCollision] {
  val id: ShapeId = ShapeId("smithy4s.example", "ProductCollision")

  val hints: Hints = Hints.empty

  // constructor using the original order from the spec
  private def make(_productArity: Int, _productElementNames: String, _productIterator: String, _productPrefix: String): ProductCollision = ProductCollision(_productArity, _productElementNames, _productIterator, _productPrefix)

  implicit val schema: Schema[ProductCollision] = struct[ProductCollision](
    int.required[ProductCollision]("productArity", _._productArity),
    string.required[ProductCollision]("productElementNames", _._productElementNames),
    string.required[ProductCollision]("productIterator", _._productIterator),
    string.required[ProductCollision]("productPrefix", _._productPrefix),
  )(make).withId(id).addHints(hints)
}
