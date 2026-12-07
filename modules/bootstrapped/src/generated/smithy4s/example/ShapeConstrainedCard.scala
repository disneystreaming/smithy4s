package smithy4s.example

import smithy4s.Enumeration
import smithy4s.Hints
import smithy4s.Schema
import smithy4s.ShapeId
import smithy4s.ShapeTag
import smithy4s.schema.Schema.intEnumeration

sealed abstract class ShapeConstrainedCard(_name: String, _stringValue: String, _intValue: Int, _hints: Hints) extends Enumeration.Value {
  override type EnumType = ShapeConstrainedCard
  override val name: String = _name
  override val stringValue: String = _stringValue
  override val intValue: Int = _intValue
  override val hints: Hints = _hints
  override def enumeration: Enumeration[EnumType] = ShapeConstrainedCard
  @inline final def widen: ShapeConstrainedCard = this
}
object ShapeConstrainedCard extends Enumeration[ShapeConstrainedCard] with ShapeTag.Companion[ShapeConstrainedCard] {
  val id: ShapeId = ShapeId("smithy4s.example", "ShapeConstrainedCard")

  val hints: Hints = Hints.empty

  case object TWO extends ShapeConstrainedCard("TWO", "TWO", 2, Hints.empty)
  case object THREE extends ShapeConstrainedCard("THREE", "THREE", 3, Hints.empty)

  val values: List[ShapeConstrainedCard] = List(
    TWO,
    THREE,
  )
  implicit val schema: Schema[ShapeConstrainedCard] = intEnumeration(values).withId(id).addHints(hints).validated(smithy.api.Range(min = Some(scala.math.BigDecimal("2")), max = Some(scala.math.BigDecimal("10"))))
}
