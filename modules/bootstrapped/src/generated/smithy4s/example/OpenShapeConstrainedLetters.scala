package smithy4s.example

import smithy4s.Enumeration
import smithy4s.Hints
import smithy4s.Schema
import smithy4s.ShapeId
import smithy4s.ShapeTag
import smithy4s.schema.Schema.openStringEnumeration

sealed abstract class OpenShapeConstrainedLetters(_name: String, _stringValue: String, _intValue: Int, _hints: Hints) extends Enumeration.Value {
  override type EnumType = OpenShapeConstrainedLetters
  override val name: String = _name
  override val stringValue: String = _stringValue
  override val intValue: Int = _intValue
  override val hints: Hints = _hints
  override def enumeration: Enumeration[EnumType] = OpenShapeConstrainedLetters
  @inline final def widen: OpenShapeConstrainedLetters = this
}
object OpenShapeConstrainedLetters extends Enumeration[OpenShapeConstrainedLetters] with ShapeTag.Companion[OpenShapeConstrainedLetters] {
  val id: ShapeId = ShapeId("smithy4s.example", "OpenShapeConstrainedLetters")

  val hints: Hints = Hints(
    Hints.dynamic(ShapeId("alloy", "openEnum"), smithy4s.Document.obj()),
  )

  case object AA extends OpenShapeConstrainedLetters("AA", "AA", 0, Hints.empty)
  final case class $Unknown(str: String) extends OpenShapeConstrainedLetters("$Unknown", str, -1, Hints.empty)

  val $unknown: String => OpenShapeConstrainedLetters = $Unknown(_)

  def fromStringOrUnknown(s: String): OpenShapeConstrainedLetters = fromString(s).getOrElse($unknown(s))

  val values: List[OpenShapeConstrainedLetters] = List(
    AA,
  )
  implicit val schema: Schema[OpenShapeConstrainedLetters] = openStringEnumeration(values, $unknown).withId(id).addHints(hints).validated(smithy.api.Length(min = Some(2L), max = None))
}
