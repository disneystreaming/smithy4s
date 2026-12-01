package smithy4s.example

import smithy4s.Enumeration
import smithy4s.Hints
import smithy4s.Schema
import smithy4s.ShapeId
import smithy4s.ShapeTag
import smithy4s.schema.Schema.openIntEnumeration

sealed abstract class OpenShapeConstrainedCard(_name: String, _stringValue: String, _intValue: Int, _hints: Hints) extends Enumeration.Value {
  override type EnumType = OpenShapeConstrainedCard
  override val name: String = _name
  override val stringValue: String = _stringValue
  override val intValue: Int = _intValue
  override val hints: Hints = _hints
  override def enumeration: Enumeration[EnumType] = OpenShapeConstrainedCard
  @inline final def widen: OpenShapeConstrainedCard = this
}
object OpenShapeConstrainedCard extends Enumeration[OpenShapeConstrainedCard] with ShapeTag.Companion[OpenShapeConstrainedCard] {
  val id: ShapeId = ShapeId("smithy4s.example", "OpenShapeConstrainedCard")

  val hints: Hints = Hints(
    Hints.dynamic(ShapeId("alloy", "openEnum"), smithy4s.Document.obj()),
  )

  case object TWO extends OpenShapeConstrainedCard("TWO", "TWO", 2, Hints.empty)
  final case class $Unknown(int: Int) extends OpenShapeConstrainedCard("$Unknown", "$Unknown", int, Hints.empty)

  val $unknown: Int => OpenShapeConstrainedCard = $Unknown(_)

  def fromIntOrUnknown(i: Int): OpenShapeConstrainedCard = fromOrdinal(i).getOrElse($unknown(i))

  val values: List[OpenShapeConstrainedCard] = List(
    TWO,
  )
  implicit val schema: Schema[OpenShapeConstrainedCard] = openIntEnumeration(values, $unknown).withId(id).addHints(hints).validated(smithy.api.Range(min = Some(scala.math.BigDecimal("2")), max = None))
}
