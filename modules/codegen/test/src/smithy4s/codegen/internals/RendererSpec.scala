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

package smithy4s.codegen.internals

import org.scalacheck.Gen
import org.scalacheck.Prop
import software.amazon.smithy.model.Model
import software.amazon.smithy.model.shapes.EnumShape
import software.amazon.smithy.model.shapes.StructureShape

import scala.annotation.nowarn

final class RendererSpec extends munit.ScalaCheckSuite {
  import TestUtils._

  test("list member hints should be preserved") {
    val smithy =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |list ListWithMemberHints {
        |  @documentation("listFoo")
        |  @deprecated
        |  member: String
        |}
        |""".stripMargin

    val contents = generateScalaCode(smithy).values
    val definition =
      contents.find(_.contains("object ListWithMemberHints")) match {
        case None =>
          fail(
            "No generated scala file contains valid ListWithMemberHints definition"
          )
        case Some(code) => code
      }

    val memberSchemaString =
      """string.addMemberHints(Hints.dynamic(ShapeId("smithy.api", "deprecated"), smithy4s.Document.obj()), Hints.dynamic(ShapeId("smithy.api", "documentation"), smithy4s.Document.fromString("listFoo"))"""
    val requiredString =
      s"""val underlyingSchema: Schema[List[String]] = list($memberSchemaString)"""
    assert(definition.contains(requiredString))
  }

  test("map member hints should be preserved") {
    val smithy =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |map MapWithMemberHints {
        |  @documentation("mapFoo")
        |  key: String
        |
        |  @documentation("mapBar")
        |  @deprecated
        |  value: Integer
        |}
        |""".stripMargin

    val contents = generateScalaCode(smithy).values
    val definition =
      contents.find(_.contains("object MapWithMemberHints")) match {
        case None =>
          fail(
            "No generated scala file contains valid MapWithMemberHints definition"
          )
        case Some(code) => code
      }

    val keySchemaString =
      """string.addMemberHints(Hints.dynamic(ShapeId("smithy.api", "documentation"), smithy4s.Document.fromString("mapFoo")))"""
    val valueSchemaString =
      """int.addMemberHints(Hints.dynamic(ShapeId("smithy.api", "deprecated"), smithy4s.Document.obj()), Hints.dynamic(ShapeId("smithy.api", "documentation"), smithy4s.Document.fromString("mapBar")))"""
    val requiredString =
      s"""val underlyingSchema: Schema[Map[String, Int]] = map($keySchemaString, $valueSchemaString)"""
    assert(definition.contains(requiredString))
  }

  test("enum trait hints should be preserved") {
    val smithy = s"""
                    |$$version: "2.0"
                    |namespace smithy4s
                    |
                    |@documentation("this is an enum Suit")
                    |@enum([
                    |{
                    |  value: "DIAMOND",
                    |  name: "DIAMOND",
                    |  documentation: "this is a DIAMOND"
                    |},
                    |{
                    |  value: "HAERT",
                    |  name: "HAERT",
                    |  documentation: "this is a HAERT",
                    |  deprecated: true
                    |},
                    |{
                    |  value: "HEART",
                    |  name: "HEART",
                    |  documentation: "this is a HEART"
                    |},
                    |{
                    |  value: "CLUB",
                    |  name: "CLUB"
                    |},
                    |{
                    |  value: "SPADE"
                    |  name: "SPADE"
                    |}
                    |])
                    |string Suit
                    |
                    |""".stripMargin
    val contents = generateScalaCode(smithy).values
    val definition =
      contents.find(content =>
        content.contains("sealed abstract class Suit") && content.contains(
          "object Suit extends Enumeration[Suit]"
        )
      ) match {
        case None =>
          fail(
            "enum must be rendered as a sealed abstract class and its companion object"
          )
        case Some(code) => code
      }
    val classDoc = """/** this is an enum Suit
                     |  * 
                     |  * @param DIAMOND
                     |  *   this is a DIAMOND
                     |  * @param HAERT
                     |  *   this is a HAERT
                     |  * @param HEART
                     |  *   this is a HEART
                     |  */""".stripMargin
    val diamondWithDocRendered =
      List(
        """case object DIAMOND extends Suit("DIAMOND", "DIAMOND", 0, Hints.empty)""",
        """override val hints: Hints = Hints(Hints.dynamic(ShapeId("smithy.api", "documentation"), smithy4s.Document.fromString("this is a DIAMOND")))"""
      )
    // NOTE: enum trait and enum shape are not 100% compatible. For example, enum trait doesn't support deprecated$since and deprecated$message.
    val haertWithDeprecationAndDocRendered = List(
      "/** this is a HAERT */",
      "@deprecated",
      """case object HAERT extends Suit("HAERT", "HAERT", 1, Hints.empty)""",
      """override val hints: Hints = Hints(Hints.dynamic(ShapeId("smithy.api", "deprecated"), smithy4s.Document.obj()), Hints.dynamic(ShapeId("smithy.api", "documentation"), smithy4s.Document.fromString("this is a HAERT")))"""
    )

    assert(
      definition.contains(classDoc),
      "generated class must hold documentation"
    )
    assert(
      diamondWithDocRendered.forall(definition.contains),
      "DIAMOND variant must hold hints from `@enum` trait"
    )
    assert(
      haertWithDeprecationAndDocRendered.forall(definition.contains),
      "variants generated from `@enum` trait must hold hints, but deprecation hint cannot support message and since properties."
    )
    assert(
      !definition.contains("smithy.api.Enum"),
      "smithy.api.Enum must be discarded"
    )

  }

  test("unnamed enum trait can be rendered as enum") {
    val smithy = """
                   |
                   |$version: "2.0"
                   |
                   |namespace smithy4s
                   |
                   |@enum([
                   |{
                   |  value: "HEAD"
                   |},
                   |{
                   |  value: "t:a$i\\l"
                   |}
                   |])
                   |string Coin
                   |""".stripMargin
    val contents = generateScalaCode(smithy).values
    val definition =
      contents.find(content =>
        content.contains("sealed abstract class Coin") && content.contains(
          "object Coin extends Enumeration[Coin]"
        )
      ) match {
        case None =>
          fail(
            "enum must be rendered as a sealed abstract class and its companion object"
          )
        case Some(code) => code
      }
    assert(
      definition.contains(
        """case object HEAD extends Coin("HEAD", "HEAD", 0, Hints.empty)"""
      ),
      "enum trait value without name must be rendered as enum variant"
    )
    assert(
      definition.contains(
        """case object TAIL extends Coin("TAIL", s"t:a$$i\\l", 1, Hints.empty)"""
      ),
      "enum trait value without name but with non alphanumeric value must be rendered as enum variant"
    )
  }

  test("enum hints should be preserved") {
    val smithy = """
                   |$version: "2.0"
                   |
                   |namespace smithy4s
                   |
                   |@documentation("this is an enum Suit")
                   |enum Suit {
                   |  @documentation("this is a DIAMOND")
                   |  DIAMOND
                   |  /// this is a HAERT
                   |  @deprecated(since:"0.0.0", message: "typo")
                   |  HAERT
                   |  /// this is a HEART
                   |  HEART
                   |  CLUB
                   |  SPADE
                   |}
                   |
                   |""".stripMargin
    val contents = generateScalaCode(smithy).values
    val definition =
      contents.find(content =>
        content.contains("sealed abstract class Suit") && content.contains(
          "object Suit extends Enumeration[Suit]"
        )
      ) match {
        case None =>
          fail(
            "enum must be rendered as a sealed abstract class and its companion object"
          )
        case Some(code) => code
      }
    val classDoc = """/** this is an enum Suit
                     |  * 
                     |  * @param DIAMOND
                     |  *   this is a DIAMOND
                     |  * @param HAERT
                     |  *   this is a HAERT
                     |  * @param HEART
                     |  *   this is a HEART
                     |  */""".stripMargin
    val diamondWithDocRendered =
      """  case object DIAMOND extends Suit("DIAMOND", "DIAMOND", 0, Hints.empty) {
        |    override val hints: Hints = Hints(Hints.dynamic(ShapeId("smithy.api", "documentation"), smithy4s.Document.fromString("this is a DIAMOND")))
        |  }""".stripMargin
    val haertWithDeprecationAndDocRendered =
      """|  /** this is a HAERT */
         |  @deprecated(message = "typo", since = "0.0.0")
         |  case object HAERT extends Suit("HAERT", "HAERT", 1, Hints.empty) {
         |    override val hints: Hints = Hints(Hints.dynamic(ShapeId("smithy.api", "deprecated"), smithy4s.Document.obj("since" -> smithy4s.Document.fromString("0.0.0"), "message" -> smithy4s.Document.fromString("typo"))), Hints.dynamic(ShapeId("smithy.api", "documentation"), smithy4s.Document.fromString("this is a HAERT")))
         |  }""".stripMargin

    assert(
      definition.contains(classDoc),
      "generated class must hold documentation for itself and variants with doc hint."
    )
    assert(
      definition.contains(diamondWithDocRendered),
      "DIAMOND variant must hold hints from `@enum` trait"
    )
    assert(
      definition.contains(haertWithDeprecationAndDocRendered),
      "variants generated from enum shape must hold hints and deprecation hint must keep message and since properties."
    )
  }

  test(
    "constraint traits applied to enum shapes should be rendered as validations"
  ) {
    val smithy = """
                   |$version: "2.0"
                   |
                   |namespace smithy4s
                   |
                   |@length(min: 2)
                   |@pattern("^[A-Z]+$")
                   |enum ConstrainedLetters {
                   |  AA
                   |  BB
                   |}
                   |
                   |@range(min: 2, max: 10)
                   |intEnum ConstrainedCard {
                   |  @enumValue(2)
                   |  TWO
                   |
                   |  @enumValue(3)
                   |  THREE
                   |}
                   |""".stripMargin

    val contents = generateScalaCode(smithy).values
    val stringEnum = contents
      .find(
        _.contains(
          "object ConstrainedLetters extends Enumeration[ConstrainedLetters]"
        )
      )
      .getOrElse(fail("No generated scala file contains ConstrainedLetters"))
    val intEnum = contents
      .find(
        _.contains(
          "object ConstrainedCard extends Enumeration[ConstrainedCard]"
        )
      )
      .getOrElse(fail("No generated scala file contains ConstrainedCard"))

    val stringSchema =
      "implicit val schema: Schema[ConstrainedLetters] = stringEnumeration(values).withId(id).addHints(hints)"
    assert(stringEnum.contains(stringSchema + ".validated(smithy.api.Length("))
    assert(stringEnum.contains(".validated(smithy.api.Pattern("))

    val intSchema =
      "implicit val schema: Schema[ConstrainedCard] = intEnumeration(values).withId(id).addHints(hints)"
    assert(intEnum.contains(intSchema + ".validated(smithy.api.Range("))
  }

  test("structure must generate final case class") {
    val smithy =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |structure GetObjectInput {
        |  key: String
        |}
        |""".stripMargin

    val contents = generateScalaCode(smithy).values
    val requiredString =
      "final case class GetObjectInput(key: Option[String] = None)"
    val caseClass = contents.find(_.contains(requiredString))

    assert(caseClass.isDefined)
  }

  test("union should generate final case classes") {
    val smithy =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |union Foo {
        | int: Integer,
        | str: String
        |}
        |""".stripMargin

    val contents = generateScalaCode(smithy).values
    val requiredIntCase = "final case class IntCase(int: Int)"
    val requiredStrCase = "final case class StrCase(str: String)"

    assert(contents.exists(_.contains(requiredIntCase)))
    assert(contents.exists(_.contains(requiredStrCase)))
  }

  test("unspecified members of deprecated trait are rendered as N/A") {
    val smithy =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |@deprecated
        |integer MyInt
        |
        |@deprecated(message: "msg")
        |string MyString
        |
        |@deprecated(since: "0.0.0")
        |boolean MyBool
        |""".stripMargin

    val contents = generateScalaCode(smithy).values
    assert(
      contents.exists(
        _.contains("""@deprecated(message = "N/A", since = "N/A")""")
      )
    )
    assert(
      contents.exists(
        _.contains("""@deprecated(message = "msg", since = "N/A")""")
      )
    )
    assert(
      contents.exists(
        _.contains("""@deprecated(message = "N/A", since = "0.0.0")""")
      )
    )
  }
  test(
    "service annotated with @generateServiceProduct also generates a service product"
  ) {
    val smithy =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |use smithy4s.meta#generateServiceProduct
        |
        |@generateServiceProduct
        |service MyService {
        |  version: "1.0.0"
        |}
        |""".stripMargin

    val contents = generateScalaCode(smithy).values

    List(
      "trait MyServiceProductGen",
      "object MyServiceProductGen extends ServiceProduct[MyServiceProductGen]",
      "object MyServiceGen extends Service.Mixin[MyServiceGen, MyServiceOperation] with ServiceProduct.Mirror[MyServiceGen]",
      "  type Prod[F[_, _, _, _, _]] = MyServiceProductGen[F]\n" +
        "  val serviceProduct: ServiceProduct.Aux[MyServiceProductGen, MyServiceGen] = MyServiceProductGen"
    ).foreach(str => assert(contents.exists(_.contains(str))))
  }
  test(
    "service not annotated with @generateServiceProduct doesn't generate any extra code"
  ) {
    val smithy = """
                   |$version: "2.0"
                   |
                   |namespace smithy4s
                   |
                   |service MyService {
                   |  version: "1.0.0"
                   |}
                   |""".stripMargin

    val contents = generateScalaCode(smithy).values

    assert(!contents.exists(_.contains("ServiceProduct")))
  }
  test(
    "string literal not containing $ is rendered as an uninterpolated string"
  ) {
    val smithy = """
                   |$version: "2.0"
                   |
                   |namespace smithy4s
                   |
                   |@documentation("foo bar")
                   |string MyString
                   |""".stripMargin

    val contents = generateScalaCode(smithy).values

    assert(
      contents.exists(
        _.contains(
          """Hints.dynamic(ShapeId("smithy.api", "documentation"), smithy4s.Document.fromString("foo bar"))"""
        )
      )
    )
  }
  test(
    "string literal containing $ is rendered as an interpolated string with $ escaped as $$"
  ) {
    val smithy = """
                   |$version: "2.0"
                   |
                   |namespace smithy4s
                   |
                   |@documentation("foo $bar")
                   |string MyString
                   |""".stripMargin

    val contents = generateScalaCode(smithy).values

    assert(
      contents.exists(
        _.contains(
          """Hints.dynamic(ShapeId("smithy.api", "documentation"), smithy4s.Document.fromString(s"foo $$bar"))"""
        )
      )
    )
  }

  test(
    "string literal containing $ and \" is rendered correctly"
  ) {
    val smithy = """
                   |$version: "2.0"
                   |
                   |namespace smithy4s
                   |
                   |/// foo $ "
                   |string MyString
                   |""".stripMargin

    val contents = generateScalaCode(smithy).values

    @nowarn("msg=possible missing interpolator")
    val expected =
      """Hints.dynamic(ShapeId("smithy.api", "documentation"), smithy4s.Document.fromString(s"foo $$ ${'\"'}"))"""
    assert(
      contents.exists(
        _.contains(
          expected
        )
      )
    )
    assert(s"foo $$ ${'\"'}" == "foo $ \"")
  }

  test(
    "string literal containing /* is rendered as a string with * escaped as &ast;"
  ) {
    val smithy = """
                   |$version: "2.0"
                   |
                   |namespace smithy4s
                   |
                   |@documentation("/*")
                   |string MyString
                   |""".stripMargin

    val contents = generateScalaCode(smithy).values

    assert(contents.exists(_.contains("/** /&ast; */")))
    assert(
      contents.exists(
        _.contains(
          """Hints.dynamic(ShapeId("smithy.api", "documentation"), smithy4s.Document.fromString("/*"))"""
        )
      )
    )
  }

  test("trait with subcomponent targeting smithy.api#Unit") {
    val smithy =
      """
        |$version: "2"
        |
        |namespace input
        |
        |@trait
        |union myTrait {
        |    u: Unit
        |}
        |
        |@myTrait(u: {
        |
        |})
        |string Example
        |""".stripMargin

    val contents = generateScalaCode(smithy).values

    assert(
      contents.exists(
        _.contains(
          "sealed trait MyTrait extends scala.Product with scala.Serializable"
        )
      )
    )
  }

  test(
    "generated code of a shape that is applied @scalaImports should contain imports"
  ) {

    val structure =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |use smithy4s.meta#scalaImports
        |
        |apply smithy4s#MyStruct @scalaImports(
        |  ["smithy4s.providers._"]
        |)
        |
        |structure MyStruct {
        | str: String
        |}
        |""".stripMargin

    val service =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |use smithy4s.meta#scalaImports
        |
        |apply smithy4s#MyService @scalaImports(
        |  ["smithy4s.providers._"]
        |)
        |
        |
        |service MyService {
        |  version: "1.0.0"
        |}
        |""".stripMargin

    val union =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |use smithy4s.meta#scalaImports
        |
        |apply smithy4s#MyUnion @scalaImports(
        |  ["smithy4s.providers._"]
        |)
        |
        |union MyUnion {
        | int: Integer,
        | str: String
        |}
        |""".stripMargin

    val myEnum =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |use smithy4s.meta#scalaImports
        |
        |apply smithy4s#MyEnum @scalaImports(
        |  ["smithy4s.providers._"]
        |)
        |
        |enum MyEnum {
        | Right = "right"
        | Left = "left"
        |}
        |""".stripMargin

    List(structure, service, union, myEnum).foreach { smithy =>
      val contents = generateScalaCode(smithy).values

      assert(
        contents.exists(_.contains("import smithy4s.providers._")),
        "generated code should contain imports"
      )
    }

  }

  test("mix refinement and scalaImports work") {

    val smithy =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |use smithy4s.meta#refinement
        |use smithy4s.meta#scalaImports
        |
        |@trait(selector: "integer")
        |structure SizeFormat { }
        |
        |apply smithy4s#SizeFormat @refinement(
        |  targetType: "smithy4s.types.Natural"
        |  providerImport: "smithy4s.providers._"
        |)
        |
        |@SizeFormat
        |integer Size
        |
        |structure Input {
        |
        |@range(min: 1, max: 100)
        |size: Size
        |
        |}
        |
        |apply smithy4s#Input @scalaImports(
        |  ["smithy4s.providers._"]
        |)
        |""".stripMargin

    val allContents = generateScalaCode(smithy)

    assert(
      allContents("smithy4s.Size").contains("import smithy4s.providers._"),
      "generated code should contain imports"
    )

    assert(
      allContents("smithy4s.Input").contains("import smithy4s.providers._"),
      "generated code should contain imports"
    )

  }

  property("enumeration order is preserved") {

    // custom input to avoid scalacheck shrinking
    case class Input(identifiers: List[String])
    Prop.forAll(
      Gen
        .nonEmptyListOf(Gen.identifier.map(_.toUpperCase()))
        .map(_.distinct)
        .map(Input(_))
    ) { input =>
      import input.identifiers
      val builder = EnumShape.builder().id("input#MyEnum")
      identifiers.foreach(id => builder.addMember(id, id))
      val enumShape = builder.build()
      val unitShape = StructureShape.builder().id("smithy.api#Unit").build()

      val model = Model.builder().addShapes(unitShape, enumShape).build()

      val allContents = generateScalaCode(model)
      allContents.values.exists { fileContent =>
        val cleanLines = fileContent.linesIterator
          .map(_.trim().replace(",", "")) // removing whitespace and commas
          .toList

        cleanLines.containsSlice(identifiers)
      }
    }
  }

  test("newtype with constraint and validateNewtype annotation") {
    val smithy = """
                   |$version: "2"
                   |
                   |namespace smithy4s.example
                   |
                   |use smithy4s.meta#validateNewtype
                   |
                   |@length(min: 1, max: 10)
                   |@validateNewtype
                   |string MyValidatedString
                   |
                   |structure ValidatedFoo {
                   |  mvs: MyValidatedString
                   |}
                   |""".stripMargin

    val contents = generateScalaCode(smithy).values

    assert(
      contents.exists(
        _.contains("object MyValidatedString extends ValidatedNewtype[String]")
      )
    )
    assert(
      contents.exists(
        _.contains(
          "final case class ValidatedFoo(mvs: Option[MyValidatedString] = None)"
        )
      )
    )
  }

  // regression test for https://github.com/disneystreaming/smithy4s/issues/1655
  test("validated newtypes force creation of a package object") {
    val smithy =
      """$version: "2"
        |
        |namespace smithy4s.example
        |
        |use smithy4s.meta#validateNewtype
        |
        |@validateNewtype
        |@length(min: 1)
        |string SomeValidatedNewtype
        |""".stripMargin

    val files = generateScalaCode(smithy).keySet

    assert(
      files.contains("smithy4s.example.package"),
      files.toString + " should contain smithy4s.example.package"
    )

  }

  test(
    "package object detection matches rendering for empty and non-empty units"
  ) {
    def compilationUnit(smithy: String): CompilationUnit =
      SmithyToIR(loadModel(smithy), "input")

    val structureOnly = compilationUnit(
      """$version: "2"
        |
        |namespace input
        |
        |structure OnlyStructure {}
        |""".stripMargin
    )
    val withTypeAlias = compilationUnit(
      """$version: "2"
        |
        |namespace input
        |
        |string Demo
        |""".stripMargin
    )
    val withService = compilationUnit(
      """$version: "2"
        |
        |namespace input
        |
        |service DemoService {
        |  version: "1"
        |}
        |""".stripMargin
    )

    List(
      structureOnly -> false,
      withTypeAlias -> true,
      withService -> true
    ).foreach { case (unit, expected) =>
      assertEquals(unit.generatesPackageObject, expected)
      assertEquals(
        new Renderer(unit).renderPackageContents.isDefined,
        unit.generatesPackageObject
      )
    }
  }

  // regression test for https://github.com/disneystreaming/smithy4s/issues/1343
  test("Package shapes do not collide with package objects") {
    List("Package", "package").foreach { shapeName =>
      val smithy =
        s"""$$version: "2"
           |
           |namespace input
           |
           |structure $shapeName {
           |}
           |
           |string Demo
           |""".stripMargin

      val files = generateScalaCode(smithy)

      assert(
        files.contains("input.package"),
        files.keySet.toString + " should contain input.package"
      )
      assert(
        files.contains("input._Package"),
        files.keySet.toString + " should contain input._Package"
      )
      assertEquals(
        files.keySet.map(_.toLowerCase).size,
        files.keySet.size
      )
      assert(
        files("input._Package").contains("final case class _Package()")
      )
      assert(
        files("input.package").contains("type Demo = input.Demo.Type")
      )
    }
  }

  test("Package shape name is preserved when no package object is generated") {
    val smithy =
      """$version: "2"
        |
        |namespace input
        |
        |structure Package {
        |}
        |""".stripMargin

    val files = generateScalaCode(smithy)

    assert(files.contains("input.Package"), files.keySet.toString)
    assert(!files.contains("input._Package"), files.keySet.toString)
  }

  test("Package newtypes remain newtypes when renamed") {
    val smithy =
      """$version: "2"
        |
        |namespace input
        |
        |string Package
        |
        |structure UsesPackage {
        |  package: Package
        |}
        |""".stripMargin

    val files = generateScalaCode(smithy)

    assert(
      files("input._Package").contains(
        "object _Package extends Newtype[String]"
      )
    )
    assert(
      files("input.UsesPackage")
        .contains(
          "final case class UsesPackage(_package: Option[_Package] = None)"
        )
    )
  }

  test("Package references across namespaces use collision-free names") {
    val input =
      """$version: "2"
        |
        |namespace input
        |
        |structure Package {
        |}
        |
        |string Demo
        |""".stripMargin
    val other =
      """$version: "2"
        |
        |namespace other
        |
        |use input#Package
        |
        |structure UsesPackage {
        |  package: Package
        |}
        |""".stripMargin

    val files = generateScalaCode(input, other)
    val definition = files("other.UsesPackage")

    assert(definition.contains("_Package"), definition)
    assert(!definition.contains("input.Package"), definition)
    assert(!definition.contains("import input.Package"), definition)
  }

  test("Package references are protected in reserved package namespaces") {
    val smithy =
      """$version: "2"
        |
        |namespace input.package
        |
        |structure Package {
        |}
        |
        |string Demo
        |
        |structure UsesPackage {
        |  package: Package
        |}
        |""".stripMargin

    val files = generateScalaCode(smithy)

    assert(files.contains("input._package._Package"), files.keySet.toString)
    assert(
      files("input._package.UsesPackage")
        .contains(
          "final case class UsesPackage(_package: Option[_Package] = None)"
        )
    )
  }

  test("nullable fields should be rendered as smithy4s.Nullable") {
    val smithy =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |use alloy#nullable
        |
        |structure NullableExample {
        |  @nullable
        |  @required
        |  nullableString: String
        |}
        |""".stripMargin

    val contents = generateScalaCode(smithy).values
    val definition =
      contents.find(_.contains("final case class NullableExample")).get

    assert(
      definition.contains("nullableString: Nullable[String]"),
      s"$definition does not contain Nullable[String]"
    )
  }

  test("sparse collection types should be rendered as Nullable") {
    val smithy =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |@sparse
        |list SparseStringList {
        |  member: String
        |}
        |
        |@sparse
        |map SparseStringMap {
        |  key: String
        |  value: String
        |}
        |""".stripMargin

    val contents = generateScalaCode(smithy).values

    val listDefinition =
      contents.find(_.contains("object SparseStringList")).getOrElse {
        fail("No SparseStringList definition")
      }

    val mapDefinition =
      contents.find(_.contains("object SparseStringMap")).getOrElse {
        fail("No SparseStringMap definition")
      }

    val sparseListSchema =
      "val underlyingSchema: Schema[List[Nullable[String]]] = list(string.nullable)"
    assert(listDefinition.contains(sparseListSchema))

    val sparseMapSchema =
      "val underlyingSchema: Schema[Map[String, Nullable[String]]] = map(string, string.nullable)"
    assert(mapDefinition.contains(sparseMapSchema))
  }

  test("large numeric defaults and range bounds are rendered exactly") {
    val smithy =
      """
        |$version: "2.0"
        |
        |namespace smithy4s
        |
        |structure BigNumbers {
        |  bigInt: BigInteger = 4294967296
        |  bigDec: BigDecimal = 9007199254740993
        |  @range(max: 9007199254740993)
        |  long: Long
        |  doc: Document = 18446744073709551616
        |  fracDoc: Document = 1.5e400
        |  frac: BigDecimal = 0.1000000000000000055511151231257827
        |}
        |""".stripMargin

    val contents = generateScalaCode(smithy).values
    val definition =
      contents.find(_.contains("object BigNumbers")).getOrElse {
        fail("No BigNumbers definition")
      }

    assert(
      definition.contains(
        """bigInt: BigInt = scala.math.BigInt("4294967296")"""
      )
    )
    assert(
      definition.contains(
        """bigDec: BigDecimal = scala.math.BigDecimal("9007199254740993")"""
      )
    )
    assert(
      definition.contains(
        """max = Some(scala.math.BigDecimal("9007199254740993"))"""
      )
    )
    assert(
      definition.contains(
        """smithy4s.Document.fromBigDecimal(scala.math.BigDecimal("18446744073709551616"))"""
      )
    )
    assert(
      definition.contains(
        """smithy4s.Document.fromBigDecimal(scala.math.BigDecimal("1.5E+400"))"""
      )
    )
    assert(
      definition.contains(
        """smithy4s.Document.fromBigDecimal(scala.math.BigDecimal("0.1000000000000000055511151231257827"))"""
      )
    )
    assert(
      !definition.contains(
        """scala.math.BigDecimal("9007199254740992")"""
      )
    )
  }

  test("typeclass instances are rendered in a stable order") {
    // Several traits, so that an unordered (hash-based) traversal is very unlikely to match the expected order by chance.
    val smithy =
      """
        |$version: "2.0"
        |
        |namespace smithy4s.example
        |
        |use smithy4s.meta#typeclass
        |
        |@trait
        |@typeclass(targetType: "test.TcOne", interpreter: "test.TcOneInterpreter")
        |structure one {}
        |
        |@trait
        |@typeclass(targetType: "test.TcTwo", interpreter: "test.TcTwoInterpreter")
        |structure two {}
        |
        |@trait
        |@typeclass(targetType: "test.TcThree", interpreter: "test.TcThreeInterpreter")
        |structure three {}
        |
        |@trait
        |@typeclass(targetType: "test.TcFour", interpreter: "test.TcFourInterpreter")
        |structure four {}
        |
        |@trait
        |@typeclass(targetType: "test.TcFive", interpreter: "test.TcFiveInterpreter")
        |structure five {}
        |
        |@trait
        |@typeclass(targetType: "test.TcSix", interpreter: "test.TcSixInterpreter")
        |structure six {}
        |
        |@one @two @three @four @five @six
        |structure Foo {}
        |""".stripMargin

    val definition = generateScalaCode(smithy)("smithy4s.example.Foo")
    val renderedInstances = definition.linesIterator
      .map(_.trim)
      .filter(_.startsWith("implicit val foo"))
      .map(_.stripPrefix("implicit val ").takeWhile(_ != ':'))
      .toList

    // Sorted by the typeclass trait's shape id.
    assertEquals(
      renderedInstances,
      List("fooFive", "fooFour", "fooOne", "fooSix", "fooThree", "fooTwo")
    )
  }
}
