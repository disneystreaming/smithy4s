package smithy4s.example

import smithy4s.Enumeration
import smithy4s.Hints
import smithy4s.Schema
import smithy4s.ShapeId
import smithy4s.ShapeTag
import smithy4s.schema.Schema.stringEnumeration

sealed abstract class ShapeConstrainedLetters(_name: String, _stringValue: String, _intValue: Int, _hints: Hints) extends Enumeration.Value {
  override type EnumType = ShapeConstrainedLetters
  override val name: String = _name
  override val stringValue: String = _stringValue
  override val intValue: Int = _intValue
  override val hints: Hints = _hints
  override def enumeration: Enumeration[EnumType] = ShapeConstrainedLetters
  @inline final def widen: ShapeConstrainedLetters = this
}
object ShapeConstrainedLetters extends Enumeration[ShapeConstrainedLetters] with ShapeTag.Companion[ShapeConstrainedLetters] {
  val id: ShapeId = ShapeId("smithy4s.example", "ShapeConstrainedLetters")

  val hints: Hints = Hints.empty

  case object AA extends ShapeConstrainedLetters("AA", "AA", 0, Hints.empty)
  case object BB extends ShapeConstrainedLetters("BB", "BB", 1, Hints.empty)

  val values: List[ShapeConstrainedLetters] = List(
    AA,
    BB,
  )
  implicit val schema: Schema[ShapeConstrainedLetters] = stringEnumeration(values).withId(id).addHints(hints).validated(smithy.api.Length(min = Some(2L), max = None)).validated(smithy.api.Pattern(s"^[A-Z]+$$"))
}
