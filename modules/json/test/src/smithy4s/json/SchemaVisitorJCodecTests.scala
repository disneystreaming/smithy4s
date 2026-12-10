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

package smithy4s
package json

import alloy.Discriminated
import alloy.JsonUnknown
import alloy.Untagged
import com.github.plokhotnyuk.jsoniter_scala.core.{readFromString => _, _}
import munit.FunSuite
import smithy.api.Default
import smithy.api.JsonName
import smithy.api.TimestampFormat
import smithy4s.codecs.PayloadError
import smithy4s.codecs.PayloadPath
import smithy4s.example.CheckedOrUnchecked
import smithy4s.example.CheckedOrUnchecked2
import smithy4s.example.FaceCard
import smithy4s.example.Four
import smithy4s.example.One
import smithy4s.example.OpenEnumTest
import smithy4s.example.OpenIntEnumTest
import smithy4s.example.PayloadData
import smithy4s.example.RangeCheck
import smithy4s.example.TestBiggerUnion
import smithy4s.example.Three
import smithy4s.example.UntaggedUnion
import smithy4s.json.internals.JsoniterCodecCompilerImpl
import smithy4s.schema.Field
import smithy4s.schema.Schema
import smithy4s.schema.Schema._
import smithy4s.time._

import scala.collection.compat.immutable.ArraySeq
import scala.collection.immutable.ListMap
import scala.concurrent.duration._
import scala.util.Try

class SchemaVisitorJCodecTests() extends FunSuite {

  case class Foo(a: Int, b: Option[Int])
  object Foo {
    implicit val schema: Schema[Foo] = {
      val a = int.required[Foo]("a", _.a)
      val b = int.optional[Foo]("b", _.b).addHints(JsonName("_b"))
      struct(a, b)(Foo.apply)
    }
  }

  case class FooDefaulted(a: Int)
  object FooDefaulted {
    implicit val schema: Schema[FooDefaulted] = {
      val a =
        int
          .required[FooDefaulted]("a", _.a)
          .addHints(Default(Document.fromInt(11)))
      struct(a)(FooDefaulted.apply)
    }
  }

  private val readerConfig: ReaderConfig = ReaderConfig
    .withThrowReaderExceptionWithStackTrace(true)
    .withAppendHexDumpToParseException(true)
    .withCheckForEndOfInput(false)

  def readFromString[A: JsonCodec](str: String): A = {
    com.github.plokhotnyuk.jsoniter_scala.core
      .readFromString[A](str, readerConfig)
  }

  import Json.deriveJsonCodec

  case class IntList(head: Int, tail: Option[IntList] = None)
  object IntList {
    val hints: smithy4s.Hints = smithy4s.Hints()

    implicit val schema: smithy4s.Schema[IntList] = recursive(
      struct(
        int.required[IntList]("head", _.head),
        IntList.schema.optional[IntList]("tail", _.tail)
      ) {
        IntList.apply
      }
    )
  }

  case class Baz(str: String)
  case class Bin(str: String, int: Int)

  implicit val eitherBazBinSchema: Schema[Either[Baz, Bin]] = {
    val left = struct(string.required[Baz]("str", _.str))(Baz.apply)

    val right = struct(
      string.required[Bin]("str", _.str).addHints(JsonName("binStr")),
      int.required[Bin]("int", _.int)
    )(Bin.apply)
      .addMemberHints(JsonName("binBin"))

    Schema
      .either(left, right)
      .addHints(
        Discriminated("type")
      )
  }

  case class JsonUnknownExample(
      s: String,
      i: Int,
      others: Map[String, Document]
  )

  object JsonUnknownExample {
    implicit val jsonUnknownExampleSchema: Schema[JsonUnknownExample] = {
      val s = string.required[JsonUnknownExample]("s", _.s)
      val i = int.required[JsonUnknownExample]("i", _.i)
      val others = map(string, document)
        .required[JsonUnknownExample]("others", _.others)
        .addHints(JsonUnknown())
      struct(s, i, others)(JsonUnknownExample.apply)
    }
  }

  object JsonUnknownExampleWithDefault {
    implicit val jsonUnknownExampleSchema: Schema[JsonUnknownExample] = {
      val s = string.required[JsonUnknownExample]("s", _.s)
      val i = int.required[JsonUnknownExample]("i", _.i)
      val others = map(string, document)
        .required[JsonUnknownExample]("others", _.others)
        .addHints(
          JsonUnknown(),
          Default(Document.obj("default" -> Document.fromBoolean(true)))
        )
      struct(s, i, others)(JsonUnknownExample.apply)
    }
  }

  case class JsonUnknownExampleOptional(
      s: String,
      i: Int,
      others: Option[Map[String, Document]]
  )

  object JsonUnknownExampleOptional {
    implicit val jsonUnknownExampleOptionalSchema
        : Schema[JsonUnknownExampleOptional] = {
      val s = string.required[JsonUnknownExampleOptional]("s", _.s)
      val i = int.required[JsonUnknownExampleOptional]("i", _.i)
      val others = map(string, document)
        .optional[JsonUnknownExampleOptional]("others", _.others)
        .addHints(JsonUnknown())
      struct(s, i, others)(JsonUnknownExampleOptional.apply)
    }
  }

  object JsonUnknownExampleOptionalWithDefault {
    implicit val jsonUnknownExampleOptionalSchema
        : Schema[JsonUnknownExampleOptional] = {
      val s = string.required[JsonUnknownExampleOptional]("s", _.s)
      val i = int.required[JsonUnknownExampleOptional]("i", _.i)
      val others = map(string, document)
        .optional[JsonUnknownExampleOptional]("others", _.others)
        .addHints(
          JsonUnknown(),
          Default(Document.obj("default" -> Document.fromBoolean(true)))
        )
      struct(s, i, others)(JsonUnknownExampleOptional.apply)
    }
  }

  case class Timestamps(
      epochSeconds: Timestamp,
      httpDate: Timestamp,
      dateTime: Timestamp
  )

  object Timestamps {
    def apply(timestamps: Timestamp): Timestamps =
      Timestamps(timestamps, timestamps, timestamps)
    implicit val schema: Schema[Timestamps] = {
      struct(
        timestamp
          .required[Timestamps]("epochSeconds", _.epochSeconds)
          .addHints(TimestampFormat.EPOCH_SECONDS.widen),
        timestamp
          .required[Timestamps]("httpDate", _.httpDate)
          .addHints(TimestampFormat.HTTP_DATE.widen),
        timestamp
          .required[Timestamps]("dateTime", _.dateTime)
          .addHints(TimestampFormat.DATE_TIME.widen)
      )(Timestamps.apply)
    }
  }

  test(
    "Compiling a codec for a recursive type should not blow up the stack"
  ) {
    val foo = IntList(1, Some(IntList(2)))
    val json = """{"head":1,"tail":{"head":2}}"""
    val result = writeToString[IntList](foo)
    val roundTripped = readFromString[IntList](json)
    expect.same(result, json)
    expect.same(roundTripped, foo)
  }

  test("Timestamps before linux epoch are encoded/decoded correctly") {
    def roundTripCheck(
        timestamps: Timestamps,
        expectedEpochSeconds: String,
        expectedHttpDate: String,
        expectedDateTime: String
    ) = {
      val result = writeToString(timestamps)
      expect.same(
        result,
        s"""{"epochSeconds":$expectedEpochSeconds,"httpDate":"$expectedHttpDate","dateTime":"$expectedDateTime"}"""
      )
      val decoded = readFromString[Timestamps](result)
      expect.same(decoded, timestamps)
    }
    roundTripCheck(
      timestamps = Timestamps(Timestamp(1969, 12, 31, 23, 59, 59, 123)),
      expectedEpochSeconds = "-0.999999877",
      expectedHttpDate = "Wed, 31 Dec 1969 23:59:59.000000123 GMT",
      expectedDateTime = "1969-12-31T23:59:59.000000123Z"
    )
  }

  test("Timestamp nanoseconds are encoded/decoded correctly") {
    def roundTripCheck(
        nanos: Int,
        expectedEpochSeconds: String,
        expectedHttpDate: String,
        expectedDateTime: String
    ) = {
      val timestamps = Timestamps(Timestamp(1970, 1, 1, 10, 11, 12, nanos))
      val result = writeToString(timestamps)
      expect.same(
        result,
        f"""{"epochSeconds":$expectedEpochSeconds,"httpDate":"$expectedHttpDate","dateTime":"$expectedDateTime"}"""
      )
      val decoded = readFromString[Timestamps](result)
      expect.same(decoded, timestamps)
    }
    roundTripCheck(
      nanos = 123,
      expectedEpochSeconds = "36672.000000123",
      expectedHttpDate = "Thu, 01 Jan 1970 10:11:12.000000123 GMT",
      expectedDateTime = "1970-01-01T10:11:12.000000123Z"
    )
    roundTripCheck(
      nanos = 1230,
      expectedEpochSeconds = "36672.00000123",
      expectedHttpDate = "Thu, 01 Jan 1970 10:11:12.000001230 GMT",
      expectedDateTime = "1970-01-01T10:11:12.000001230Z"
    )

    roundTripCheck(
      nanos = 123000000,
      expectedEpochSeconds = "36672.123",
      expectedHttpDate = "Thu, 01 Jan 1970 10:11:12.123 GMT",
      expectedDateTime = "1970-01-01T10:11:12.123Z"
    )

    roundTripCheck(
      nanos = 0,
      expectedEpochSeconds = "36672",
      expectedHttpDate = "Thu, 01 Jan 1970 10:11:12 GMT",
      expectedDateTime = "1970-01-01T10:11:12Z"
    )

  }

  test("Optional encode from present value") {
    val foo = Foo(1, Some(2))
    val json = """{"a":1,"_b":2}"""
    val result = writeToString[Foo](foo)
    expect.same(result, json)
  }

  test("Optional decode from present value") {
    val json = """{"a": 1, "_b": 2}"""
    val result = readFromString[Foo](json)
    expect.same(result, Foo(1, Some(2)))
  }

  test("Optional decode from defaulted value - missing") {
    val json = """{}"""
    val result = readFromString[FooDefaulted](json)
    val expected = FooDefaulted(11)
    expect.same(result, expected)
  }

  test("Optional decode from defaulted value - null") {
    val json = """{"a": null}"""
    try {
      readFromString[FooDefaulted](json)
      fail("Expected decoding to fail")
    } catch {
      case e: smithy4s.codecs.PayloadError =>
        expect.same(e.path, PayloadPath.parse(".a"))
    }
  }

  test("Optional decode from absent value") {
    val json = """{"a": 1}"""
    val result = readFromString[Foo](json)
    expect.same(result, Foo(1, None))
  }

  test("Optional decode from null value") {
    val json = """{"a": 1, "_b": null}"""
    val result = readFromString[Foo](json)
    expect.same(result, Foo(1, None))
  }

  test("Optional: path gets surfaced in errors") {
    val json = """{"a": 1, "_b": "foo"}"""
    try {
      val _ = readFromString[Foo](json)
      fail("Unexpected success")
    } catch {
      case PayloadError(path, expected, _) =>
        expect.same(path, PayloadPath("b"))
        expect.same(expected, "JsNull or int")
    }
  }

  test("Required: JsonName is used when missing required field is annotated") {
    val jsonNameValue = "oldName"
    case class Bar(name: String)
    object Bar {
      implicit val schema: Schema[Bar] = {
        val name =
          string.required[Bar]("name", _.name).addHints(JsonName(jsonNameValue))
        struct(name)(Bar.apply)
      }
    }
    val json = """{"missing": "oops"}"""
    try {
      val _ = readFromString[Bar](json)
      fail("Unexpected success")
    } catch {
      case ex @ PayloadError(path, expected, _) =>
        expect(path == PayloadPath(jsonNameValue))
        expect(expected == jsonNameValue)
        expect.same(ex.getMessage(), "Missing required field (path: .oldName)")
    }
  }

  implicit val eitherIntStringSchema: Schema[Either[Int, String]] = {
    Schema.either(int, string.addMemberHints(JsonName("_string")))
  }

  test("Union gets encoded correctly") {
    val jsonInt = """{"left":1}"""
    val jsonStr = """{"_string":"foo"}"""
    val int = writeToString[Either[Int, String]](Left(1))
    val str = writeToString[Either[Int, String]](Right("foo"))
    expect.same(int, jsonInt)
    expect.same(str, jsonStr)
  }

  test("Valid union values are parsed successfuly") {
    val jsonStr = """{"checked":"foo"}"""
    val result = readFromString[CheckedOrUnchecked](jsonStr)
    expect.same(result, CheckedOrUnchecked.CheckedCase("foo"))
  }

  test("Invalid union values fails to parse") {
    val jsonStr = """{"checked":"!@#"}"""
    val result = Try(readFromString[CheckedOrUnchecked](jsonStr)).failed
    expect.same(
      result.get,
      PayloadError(
        PayloadPath.parse(".checked"),
        "string",
        "String '!@#' does not match pattern '^\\w+$'"
      )
    )
  }

  test(
    "Constraints contribute to the discrimination process of untagged union"
  ) {
    val jsonStr = "\"foo\""
    val result = readFromString[CheckedOrUnchecked2](jsonStr)
    expect(result == CheckedOrUnchecked2.CheckedCase("foo"))
    val jsonStr2 = "\"!@#\""
    val result2 = readFromString[CheckedOrUnchecked2](jsonStr2)
    expect.same(result2, CheckedOrUnchecked2.RawCase("!@#"))
  }

  test("Discriminated union gets encoded correctly") {
    val jsonBaz = """{"type":"left","str":"test"}"""
    val jsonBin = """{"type":"binBin","binStr":"foo","int":2022}"""
    val baz = writeToString[Either[Baz, Bin]](Left(Baz("test")))
    val bin = writeToString[Either[Baz, Bin]](Right(Bin("foo", 2022)))
    expect.same(baz, jsonBaz)
    expect.same(bin, jsonBin)
  }

  test("Discriminated union decoding tolerates whitespace") {
    val json = """ { "tpe": "one" , "value": "hello" }"""
    val result = readFromString[TestBiggerUnion](json)

    expect.same(result, TestBiggerUnion.OneCase(One(Some("hello"))))
  }

  test("Discriminated union discriminator can follow other keys") {
    val json = """ { "value": "hello", "tpe": "one" }"""
    val result = readFromString[TestBiggerUnion](json)

    expect.same(result, TestBiggerUnion.OneCase(One(Some("hello"))))
  }

  test("Nested discriminated union decoding tolerates whitespace") {
    val json = """{ "testBiggerUnion": { "tpe": "one", "value": "hello" } }"""
    val result = readFromString[PayloadData](json)

    expect.same(
      result,
      PayloadData(Some(TestBiggerUnion.OneCase(One(Some("hello")))))
    )
  }

  test("Discriminated union gets routed to the correct codec") {
    val jsonBaz = """{"type":"left","str":"test"}"""
    val jsonBin = """{"type":"binBin","binStr":"foo","int":2022}"""
    val baz = readFromString[Either[Baz, Bin]](jsonBaz)
    val bin = readFromString[Either[Baz, Bin]](jsonBin)
    expect.same(baz, Left(Baz("test")))
    expect.same(bin, Right(Bin("foo", 2022)))
  }

  test("Union gets routed to the correct codec") {
    val jsonInt = """{"left":  1}"""
    val jsonStr = """{"_string": "foo"}"""
    val int = readFromString[Either[Int, String]](jsonInt)
    val str = readFromString[Either[Int, String]](jsonStr)
    expect.same(int, Left(1))
    expect.same(str, Right("foo"))
  }

  test("Union: path gets surfaced in errors") {
    val json = """{"left": null}"""
    try {
      val _ = readFromString[Either[Int, String]](json)
      fail("Unexpected success")
    } catch {
      case PayloadError(path, expected, msg) =>
        expect.same(path, PayloadPath("left"))
        expect.same(expected, "int")
        expect(msg.contains("illegal number"))

    }
  }

  test("Union: wrong shape") {
    val json = """null"""
    try {
      val _ = readFromString[Either[Int, String]](json)
      fail("Unexpected success")
    } catch {
      case PayloadError(path, expected, msg) =>
        expect.same(path, PayloadPath.root)
        expect.same(expected, "tagged-union")
        expect(msg.contains("Expected JSON object"))

    }
  }

  test("Lenient union") {
    val json = """|{
                  |  "right" : "foo",
                  |  "left" : null
                  |}
                  |""".stripMargin

    val json2 = """|{
                   |  "right": null,
                   |  "left" : 1
                   |}
                   |""".stripMargin
    val schema = Schema.either(Schema.int, Schema.string)

    implicit val codec: JsonCodec[Either[Int, String]] =
      JsoniterCodecCompilerImpl.defaultJsoniterCodecCompiler.withLenientTaggedUnionDecoding
        .fromSchema(schema)

    expect.same(readFromString[Either[Int, String]](json), Right("foo"))
    expect.same(readFromString[Either[Int, String]](json2), Left(1))
  }

  test("Lenient and regular unions have the same error messages") {
    val json = """|{
                  |  "left" : {"foo": "b"}
                  |}
                  |""".stripMargin

    val schema = Schema.either(
      Schema
        .struct[String](
          Schema.string
            .required[String]("bar", identity)
        )(identity),
      Schema
        .struct[String](
          Schema.string
            .required[String]("baz", identity)
        )(identity)
    )

    val regularCodec =
      JsoniterCodecCompilerImpl.defaultJsoniterCodecCompiler.fromSchema(schema)
    val lenientCodec =
      JsoniterCodecCompilerImpl.defaultJsoniterCodecCompiler.withLenientTaggedUnionDecoding
        .fromSchema(schema)

    def decodeCheck(codec: JsonCodec[Either[String, String]]) =
      expect.same(
        Try(
          readFromString[Either[String, String]](json)(codec)
        ).toEither.left.map(_.getMessage),
        Left("Missing required field (path: .left.bar)")
      )

    decodeCheck(regularCodec)
    decodeCheck(lenientCodec)

  }

  test("Untagged union are encoded / decoded") {
    val oneJ = """ {"three":"three_value"}"""
    val twoJ = """ {"four":4}"""
    val oneRes = readFromString[UntaggedUnion](oneJ)
    val twoRes = readFromString[UntaggedUnion](twoJ)

    expect.same(oneRes, UntaggedUnion.ThreeCase(Three("three_value")))
    expect.same(twoRes, UntaggedUnion.FourCase(Four(4)))
  }

  private val intOrBoolean: Schema[Either[Int, Boolean]] =
    Schema.either(int, boolean).addHints(Untagged())

  case class WithB[A](inner: A, b: Int)
  case class WithC[A](inner: A, c: String)
  type WithBOrWithC[A] = Either[WithB[A], WithC[A]]

  private def withBOrWithC[A](inner: Schema[A]): Schema[WithBOrWithC[A]] = {
    val withB = struct(
      inner.required[WithB[A]]("inner", _.inner),
      int.required[WithB[A]]("b", _.b)
    )(WithB[A](_, _))
    val withC = struct(
      inner.required[WithC[A]]("inner", _.inner),
      string.required[WithC[A]]("c", _.c)
    )(WithC[A](_, _))
    Schema.either(withB, withC).addHints(Untagged())
  }

  implicit val nestedUntaggedSchema
      : Schema[WithBOrWithC[Either[Int, Boolean]]] =
    withBOrWithC(intOrBoolean)

  implicit val nestedDiscriminatedSchema
      : Schema[WithBOrWithC[Either[Baz, Bin]]] =
    withBOrWithC(eitherBazBinSchema)

  sealed trait Expr
  object Expr {
    case class Not(not: Expr) extends Expr
    case class Value(value: Int) extends Expr

    implicit val schema: Schema[Expr] = recursive {
      val not = struct(schema.required[Not]("not", _.not))(Not.apply)
      val value = int.biject(Value(_))(_.value)
      union(not.oneOf[Expr]("not"), value.oneOf[Expr]("value")) {
        case _: Not   => 0
        case _: Value => 1
      }.addHints(Untagged())
    }
  }

  sealed trait Node
  object Node {
    case class A(x: Node, a: Int) extends Node
    case class B(x: Node, b: Int) extends Node
    case class Leaf(value: Int) extends Node
  }

  private val untaggedUnionError =
    PayloadError(
      PayloadPath.root,
      "untaggedUnion",
      "Could not decode untagged union"
    )

  test(
    "Untagged union decodes an alternative after one that decoded a nested untagged union"
  ) {
    val result = readFromString[WithBOrWithC[Either[Int, Boolean]]](
      """{"inner":1,"c":"foo"}"""
    )
    expect.same(result, Right(WithC(Left(1), "foo")))
  }

  test("Untagged union fails to decode an invalid nested untagged union") {
    val result = Try(
      readFromString[WithBOrWithC[Either[Int, Boolean]]](
        """{"inner":"foo","c":"foo"}"""
      )
    )
    expect.same(result.failed.get, untaggedUnionError)
  }

  test(
    "Untagged union decodes an alternative after one that decoded a discriminated union"
  ) {
    val result = readFromString[WithBOrWithC[Either[Baz, Bin]]](
      """{"inner":{"type":"left","str":"foo"},"c":"foo"}"""
    )
    expect.same(result, Right(WithC(Left(Baz("foo")), "foo")))
  }

  test(
    "Untagged union decodes an alternative after one that decoded an infinite double"
  ) {
    val codec = Json.jsoniter
      .withInfinitySupport(true)
      .fromSchema(withBOrWithC(double))
    val result = readFromString[WithBOrWithC[Double]](
      """{"inner":"Infinity","c":"foo"}"""
    )(codec)
    expect.same(result, Right(WithC(Double.PositiveInfinity, "foo")))
  }

  test("Untagged union fails at its own path when no alternative matches") {
    val result = Try(readFromString[UntaggedUnion]("""{"three":1}"""))
    expect.same(result.failed.get, untaggedUnionError)
  }

  test("Recursive untagged union is decoded") {
    val result = readFromString[Expr]("""{"not":{"not":1}}""")
    expect.same(result, Expr.Not(Expr.Not(Expr.Value(1))))
  }

  test("Recursive untagged union fails to decode an invalid nested value") {
    val result = Try(readFromString[Expr]("""{"not":{"not":"foo"}}"""))
    expect.same(result.failed.get, untaggedUnionError)
  }

  test(
    "Untagged union alternatives that share a nested value don't decode it again at every level"
  ) {
    var leaves = 0
    lazy val node: Schema[Node] = recursive {
      val a = struct(
        node.required[Node.A]("x", _.x),
        int.required[Node.A]("a", _.a)
      )(Node.A.apply)
      val b = struct(
        node.required[Node.B]("x", _.x),
        int.required[Node.B]("b", _.b)
      )(Node.B.apply)
      val leaf = int.biject { i => leaves += 1; Node.Leaf(i) }(_.value)
      union(a.oneOf[Node]("a"), b.oneOf[Node]("b"), leaf.oneOf[Node]("leaf")) {
        case _: Node.A    => 0
        case _: Node.B    => 1
        case _: Node.Leaf => 2
      }.addHints(Untagged())
    }
    def leavesDecoded(codec: JsonCodec[Node], levels: Int): Int = {
      leaves = 0
      val json = """{"x":""" * levels + "1" + "}" * levels
      val result = Try(readFromString[Node](json)(codec))
      expect.same(result.failed.get, untaggedUnionError)
      leaves
    }
    // Without a cache, each reference to the recursive schema has its own copy
    // of the union, which decodes the value once.
    val uncached = Json.jsoniter.fromSchema(node)
    val cached = Json.jsoniter.fromSchema(node, Json.jsoniter.createCache())

    expect.same(leavesDecoded(uncached, 10), leavesDecoded(uncached, 5))
    expect.same(leavesDecoded(cached, 10), 1)
  }

  test("Untagged unions nested more than the maximum depth fail to decode") {
    val codec =
      Json.jsoniter.withMaxUntaggedUnionDepth(4).fromSchema(Expr.schema)
    def nots(n: Int) = """{"not":""" * n + "1" + "}" * n

    val result = readFromString[Expr](nots(3))(codec)
    val tooDeep = Try(readFromString[Expr](nots(4))(codec))

    expect.same(result, Expr.Not(Expr.Not(Expr.Not(Expr.Value(1)))))
    expect.same(
      tooDeep.failed.get,
      PayloadError(
        PayloadPath.parse(".not.not.not.not"),
        "untaggedUnion",
        "Untagged unions are nested more than 4 deep"
      )
    )
  }

  test("Int Enum gets encoded/decoded correctly") {
    val jsonInt = "1"
    val int = writeToString[FaceCard](FaceCard.JACK)
    val roundTripped = readFromString[FaceCard](int)
    expect.same(int, jsonInt)
    expect.same(roundTripped, FaceCard.JACK)
  }

  test("Open Int Enum gets encoded/decoded correctly - known value") {
    val jsonInt = "1"
    val in = writeToString[OpenIntEnumTest](OpenIntEnumTest.ONE)
    val roundTripped = readFromString[OpenIntEnumTest](in)
    expect.same(in, jsonInt)
    expect.same(roundTripped, OpenIntEnumTest.ONE)
  }

  test("Open Int Enum gets encoded/decoded correctly - unknown value") {
    val jsonInt = "123"
    val in = writeToString[OpenIntEnumTest](OpenIntEnumTest.$Unknown(123))
    val roundTripped = readFromString[OpenIntEnumTest](in)
    expect.same(in, jsonInt)
    expect.same(roundTripped, OpenIntEnumTest.$Unknown(123))
  }

  test("Open String Enum gets encoded/decoded correctly - known value") {
    val jsonStr = "\"ONE\""
    val in = writeToString[OpenEnumTest](OpenEnumTest.ONE)
    val roundTripped = readFromString[OpenEnumTest](in)
    expect.same(in, jsonStr)
    expect.same(roundTripped, OpenEnumTest.ONE)
  }

  test("Open String Enum gets encoded/decoded correctly - unknown value") {
    val jsonStr = "\"SOMETHING\""
    val in = writeToString[OpenEnumTest](OpenEnumTest.$Unknown("SOMETHING"))
    val roundTripped = readFromString[OpenEnumTest](in)
    expect.same(in, jsonStr)
    expect.same(roundTripped, OpenEnumTest.$Unknown("SOMETHING"))
  }

  implicit val blobSchema: Schema[Blob] = blob

  test("byte arrays are encoded as base64") {
    val bytes = Blob("foobar")
    val bytesJson = writeToString(bytes)
    val decoded = readFromString[Blob](bytesJson)
    expect.same(bytesJson, "\"Zm9vYmFy\"")
    expect.same(decoded, bytes)
  }

  implicit val documentSchema: Schema[Document] = document
  test("documents get encoded as json") {
    import Document._
    val doc: Document = DObject(
      ListMap(
        "int" -> DNumber(BigDecimal(1)),
        "str" -> DString("hello"),
        "null" -> DNull,
        "bool" -> DBoolean(true),
        "array" -> DArray(IndexedSeq(DString("foo"), DString("bar")))
      )
    )
    val documentJson = writeToString(doc)
    val expected =
      """{"int":1,"str":"hello","null":null,"bool":true,"array":["foo","bar"]}"""

    val decoded = readFromString[Document](documentJson)

    expect.same(documentJson, expected)
    expect.same(decoded, doc)
  }

  test("empty document arrays can be encoded (#1158)") {
    val doc: Document = Document.array()
    val documentJson = writeToString(doc)
    val expected =
      """[]"""

    val decoded = readFromString[Document](documentJson)

    expect.same(documentJson, expected)
    expect.same(decoded, doc)
  }

  test("document arrays backed by Object[] can be encoded") {
    val objectArray: Array[Any] =
      Array(Document.fromString("hello"), Document.fromInt(42))
    val doc: Document = Document.DArray(
      ArraySeq.unsafeWrapArray(objectArray).asInstanceOf[IndexedSeq[Document]]
    )
    val documentJson = writeToString(doc)
    val expected =
      """["hello",42]"""

    val decoded = readFromString[Document](documentJson)

    expect.same(documentJson, expected)
    expect.same(decoded, doc)
  }

  test("Range checks are performed correctly") {
    val json = """{"qty":0}"""
    val result = util.Try(readFromString[RangeCheck](json))
    expect(
      result.failed.get.getMessage == "Input must be >= 1, but was 0 (path: .qty)"
    )
  }

  case class Bar(
      str: Option[String],
      lst: Option[List[Int]],
      int: Option[Int]
  )
  object Bar {
    val maxLength = 10
    val lengthHint = smithy.api.Length(max = Some(maxLength.toLong))
    val rangeHint = smithy.api.Range(max = Some(maxLength.toLong))
    implicit val schema: Schema[Bar] = {
      val str = string
        .validated(lengthHint)
        .optional[Bar]("str", _.str)
      val lst = list[Int](int)
        .validated(lengthHint)
        .optional[Bar]("lst", _.lst)
      val intS = int
        .validated(rangeHint)
        .optional[Bar]("int", _.int)
      struct(str, lst, intS)(Bar.apply)
    }
  }

  test("throw PayloadError on String violating length constraint") {
    val str = "a" * (Bar.maxLength + 1)
    val json = s"""{"str":"$str"}"""
    val result = util.Try(readFromString[Bar](json))
    expect.same(
      result.failed.get.getMessage,
      "length required to be <= 10, but was 11 (path: .str)"
    )
  }

  test("throw PayloadError on List violating length constraint") {
    val lst = List.fill(Bar.maxLength + 1)(0)
    val json = s"""{"lst": ${lst.mkString("[", ",", "]")}}"""
    val result = util.Try(readFromString[Bar](json))
    expect.same(
      result.failed.get.getMessage,
      "length required to be <= 10, but was 11 (path: .lst)"
    )
  }

  test("throw PayloadError on Int violating range constraint") {
    val int = Bar.maxLength + 1
    val json = s"""{"int":$int}"""
    val result = util.Try(readFromString[Bar](json))
    expect.same(
      result.failed.get.getMessage,
      "Input must be <= 10, but was 11 (path: .int)"
    )
  }

  case class Bar2(str: String)

  case class Foo2(bar: Bar2)
  object Foo2 {
    val maxLength = 10
    val lengthHint = smithy.api.Length(max = Some(maxLength.toLong))
    implicit val schema: Schema[Foo2] = {
      val str = string
        .validated(lengthHint)
        .required[Bar2]("str", _.str)
      val bar = struct(str)(Bar2.apply).required[Foo2]("bar", _.bar)
      struct(bar)(Foo2.apply)
    }
  }

  test(
    "throw PayloadError on Struct[Struct[String]] violating length constraint"
  ) {
    val str = "a" * (Foo2.maxLength + 1)
    val json = s"""{"bar":{"str":"$str"}}"""
    val result = util.Try(readFromString[Foo2](json))
    expect.same(
      result.failed.get.getMessage,
      "length required to be <= 10, but was 11 (path: .bar.str)"
    )
  }

  case class Foo3(bar: List[Bar2])
  object Foo3 {
    val maxLength = 10
    val lengthHint = smithy.api.Length(max = Some(maxLength.toLong))
    implicit val schema: Schema[Foo3] = {
      val str = string
        .validated(lengthHint)
        .required[Bar2]("str", _.str)
      val bar = list(struct(str)(Bar2.apply)).required[Foo3]("bar", _.bar)
      struct(bar)(Foo3.apply)
    }
  }

  test(
    "throw PayloadError on Struct[List[Struct[String]]] violating length constraint"
  ) {
    try {
      val str = "a" * (Foo3.maxLength + 1)
      val json = s"""{"bar":[{"str":"$str"}]}"""
      val _ = readFromString[Foo3](json)
      fail("Unexpected success")
    } catch {
      case PayloadError(path, _, message) =>
        expect.same(message, "length required to be <= 10, but was 11")
        expect.same(path, PayloadPath.parse("bar.0.str"))
    }
  }

  private implicit val schemaMapStringInt: Schema[Map[String, Int]] = {
    map(string, int)
  }

  test("throw PayloadError on Map inserts over maxArity") {
    try {
      val items =
        List.fill(1025)("1").map(i => s""""$i":$i""").mkString("{", ",", "}")
      val _ = readFromString[Map[String, Int]](items)
      fail("Unexpected success")
    } catch {
      case PayloadError(_, _, message) =>
        expect(message == "Input map exceeded max arity of 1024")
    }
  }

  private implicit val schemaVectorInt: Schema[List[Int]] = {
    list(int)
  }

  test("throw PayloadError on Vector inserts over maxArity") {
    try {
      val items = List.fill(1025)("1").mkString("[", ",", "]")
      val _ = readFromString[List[Int]](items)
      fail("Unexpected success")
    } catch {
      case PayloadError(_, _, message) =>
        expect.same(message, "Input List exceeded max arity of 1024")
    }
  }

  test("throw PayloadError on Document list inserts over maxArity") {
    try {
      val items = List.fill(1025)("1").mkString("[", ",", "]")
      val _ = readFromString[Document](items)
      fail("Unexpected success")
    } catch {
      case PayloadError(_, _, message) =>
        expect.same(message, "Input JSON document exceeded max arity of 1024")
    }
  }

  test("throw PayloadError on Document map inserts over maxArity") {
    try {
      val items =
        List.fill(1025)("1").map(i => s""""$i":$i""").mkString("{", ",", "}")
      val _ = readFromString[Document](items)
      fail("Unexpected success")
    } catch {
      case PayloadError(_, _, message) =>
        expect.same(message, "Input JSON document exceeded max arity of 1024")
    }
  }

  test(
    "fields marked with @required and @default should always be encoded"
  ) {
    implicit val requiredFieldSchema: Schema[String] =
      Schema
        .struct[String](
          Schema.string
            .required[String]("test", identity)
            .addHints(smithy.api.Default(Document.fromString("default")))
        )(identity)

    val json = """{"test":"default"}"""
    val result = writeToString[String]("default")
    expect.same(result, json)
  }

  test(
    "fields marked with @default but not @required should be skipped during encoding when matching default"
  ) {
    implicit val fieldSchema: Schema[String] =
      Schema
        .struct[String](
          Schema.string
            .field[String]("test", identity)
            .addHints(smithy.api.Default(Document.fromString("default")))
        )(identity)

    val json = """{}"""
    val result = writeToString[String]("default")
    expect.same(result, json)
  }

  for {
    required <- List(true, false)
    nullable <- List(true, false)
    nullDefault <- List(true, false)
  } yield {
    test(
      s"combinations of required, nullable, and null default ($required, $nullable, $nullDefault)"
    ) {
      testFieldCombination(required, nullable, nullDefault)
    }
  }

  private def testFieldCombination(
      required: Boolean,
      nullable: Boolean,
      nullDefault: Boolean
  )(implicit loc: munit.Location): Unit = {
    val toDecode = "{}"
    val hints =
      if (nullDefault) Hints(smithy.api.Default(Document.DNull))
      else Hints.empty
    // scalafmt: { maxColumn: 120 }
    if (!required && nullDefault) nonRequiredWithDefault(nullable, hints, toDecode)
    else if (required && nullable) requiredNullable(nullDefault, hints, toDecode)
    else if (!required && nullable && !nullDefault) nonRequiredNullable(hints, toDecode)
    else if (required) requiredNonNullable(nullDefault, hints, toDecode)
    else if (!nullDefault) nonRequiredNonNullable(hints, toDecode)
  }

  def nonRequiredWithDefault(
      nullable: Boolean,
      hints: Hints,
      toDecode: String
  )(implicit loc: munit.Location): Unit = {
    if (nullable) {
      case class Foo(f: Nullable[String])
      implicit val schema: Schema[Foo] =
        Schema.struct(Schema.string.nullable.field[Foo]("f", _.f).addHints(hints))(
          Foo.apply
        )
      val result = util.Try(readFromString[Foo](toDecode))
      // required = false, nullable = true, nullDefault = true
      expect.same(result.get, Foo(Nullable.Null))
    } else {
      case class Foo(f: Option[String])
      implicit val schema: Schema[Foo] =
        Schema.struct(Schema.string.optional[Foo]("f", _.f).addHints(hints))(
          Foo.apply
        )
      val result = util.Try(readFromString[Foo](toDecode))
      // required = false, nullable = false, nullDefault = true
      expect.same(result.get, Foo(None))
    }
  }

  def requiredNullable(
      nullDefault: Boolean,
      hints: Hints,
      toDecode: String
  )(implicit loc: munit.Location): Unit = {
    case class Foo(f: Nullable[String])
    implicit val schema: Schema[Foo] =
      Schema.struct(
        Schema.string.nullable.required[Foo]("f", _.f).addHints(hints)
      )(
        Foo.apply
      )
    val result = util.Try(readFromString[Foo](toDecode))
    if (nullDefault)
      // required = true, nullable = true, nullDefault = true
      expect.same(result.get, Foo(Nullable.Null))
    else
      // required = true, nullable = true, nullDefault = false
      expect(result.isFailure)
  }

  def nonRequiredNullable(
      hints: Hints,
      toDecode: String
  )(implicit loc: munit.Location): Unit = {
    case class Foo(f: Option[Nullable[String]])
    implicit val schema =
      Schema.struct(
        Schema.string.nullable.optional[Foo]("f", _.f).addHints(hints)
      )(
        Foo.apply
      )
    val result = readFromString[Foo](toDecode)
    // required = false, nullable = true, nullDefault = false
    expect.same(result, Foo(None))
  }

  def requiredNonNullable(
      nullDefault: Boolean,
      hints: Hints,
      toDecode: String
  )(implicit loc: munit.Location): Unit = {
    case class Foo(f: String)
    implicit val schema: Schema[Foo] =
      Schema.struct(Schema.string.required[Foo]("f", _.f).addHints(hints))(
        Foo.apply
      )
    val result = util.Try(readFromString[Foo](toDecode))
    // required = true, nullable = false, nullDefault = true
    if (nullDefault) expect.same(result.toOption, None)
    // required = true, nullable = false, nullDefault = false
    else expect(result.isFailure)
  }

  def nonRequiredNonNullable(
      hints: Hints,
      toDecode: String
  )(implicit loc: munit.Location): Unit = {
    case class Foo(f: Option[String])
    implicit val schema =
      Schema.struct(Schema.string.optional[Foo]("f", _.f).addHints(hints))(
        Foo.apply
      )
    val result = readFromString[Foo](toDecode)
    // required = false, nullable = false, nullDefault = false
    expect.same(result, Foo(None))
  }

  test(
    "Required refined field with a default"
  ) {
    case class Test()
    object Test extends ShapeTag.Companion[Test] {
      def id: ShapeId = ShapeId("test", "Test")
      def schema: Schema[Test] = Schema.constant(Test())
    }
    case class Foo(str: String)
    case class Bar(foo: Foo)
    implicit val provider: RefinementProvider[Test, String, Foo] =
      Refinement.drivenBy[Test](str => Right(Foo.apply(str)), _.str)
    val fieldSchema: Field[Bar, Foo] =
      Schema.string
        .refined[Foo](
          Test()
        )
        .required[Bar]("foo", _.foo)
        .addHints(smithy.api.Default(Document.fromString("")))
    implicit val schema: Schema[Bar] =
      Schema.struct[Bar](fieldSchema)(Bar.apply)

    expect.same(
      readFromString[Bar]("{\"foo\":\"test\"}"),
      Bar(Foo("test"))
    )
    expect.same(
      readFromString[Bar]("{}"),
      Bar(Foo(""))
    )
  }

  test(
    "Nullable required refined field with null default"
  ) {
    case class Test()
    object Test extends ShapeTag.Companion[Test] {
      def id: ShapeId = ShapeId("test", "Test")
      def schema: Schema[Test] = Schema.constant(Test())
    }
    case class Foo(str: String)
    case class Bar(foo: Nullable[Foo])
    implicit val provider: RefinementProvider[Test, String, Foo] =
      Refinement.drivenBy[Test](str => Right(Foo.apply(str)), _.str)
    val fieldSchema: Field[Bar, Nullable[Foo]] =
      Schema.string
        .refined[Foo](
          Test()
        )
        .nullable
        .required[Bar]("foo", _.foo)
        .addHints(smithy.api.Default(Document.DNull))
    implicit val schema: Schema[Bar] =
      Schema.struct[Bar](fieldSchema)(Bar.apply)

    expect.same(
      readFromString[Bar]("{\"foo\":\"test\"}"),
      Bar(Nullable.value(Foo("test")))
    )
    expect.same(
      readFromString[Bar]("{}"),
      Bar(Nullable.Null)
    )
  }

  case class Patchable(a: Option[Nullable[Int]])

  object Patchable {
    implicit val schema: Schema[Patchable] = {
      val a = Nullable.schema(int).optional[Patchable]("a", _.a)
      struct(a)(Patchable.apply)
    }
  }

  test("JSON patchable: Nullable.Null is encoded as null rather than missing") {
    val patchable = Patchable(Some(Nullable.Null))
    val toJson = Json.writePrettyString(patchable)
    val expectedJson = """|{
                          |  "a": null
                          |}""".stripMargin
    val fromJson = Json.read[Patchable](Blob(expectedJson))
    assertEquals(toJson, expectedJson)
    assertEquals(fromJson, Right(patchable))
  }

  test("JSON patchable: None is encoded as absent") {
    val patchable = Patchable(None)
    val toJson = Json.writeBlob(patchable)
    val expectedJson = Blob("""{}""")
    val fromJson = Json.read[Patchable](expectedJson)
    assertEquals(toJson, expectedJson)
    assertEquals(fromJson, Right(patchable))
  }

  test("unknown field decoding: no unknown field in payload") {
    val jsonString = """{"s": "foo", "i": 67}"""
    val expected = JsonUnknownExample("foo", 67, Map.empty)

    val res = readFromString[JsonUnknownExample](jsonString)

    assertEquals(res, expected)
  }

  test("unknown field decoding: no unknown field in payload with default") {
    import JsonUnknownExampleWithDefault._
    val jsonString = """{"s": "foo", "i": 67}"""
    val expected = JsonUnknownExample(
      "foo",
      67,
      Map("default" -> Document.fromBoolean(true))
    )

    val res = readFromString[JsonUnknownExample](jsonString)

    assertEquals(res, expected)
  }

  test(
    "unknown field decoding: no unknown field in payload, optional field"
  ) {
    val jsonString = """{"s": "foo", "i": 67}"""
    val expected = JsonUnknownExampleOptional("foo", 67, None)

    val res = readFromString[JsonUnknownExampleOptional](jsonString)

    assertEquals(res, expected)
  }

  test(
    "unknown field decoding: no unknown field in payload, optional field with default"
  ) {
    import JsonUnknownExampleOptionalWithDefault._
    val jsonString = """{"s": "foo", "i": 67}"""
    val expected = JsonUnknownExampleOptional(
      "foo",
      67,
      Some(Map("default" -> Document.fromBoolean(true)))
    )

    val res = readFromString[JsonUnknownExampleOptional](jsonString)

    assertEquals(res, expected)
  }

  test("unknown field decoding: with unknown fields in payload") {
    val jsonString =
      """{"s": "foo", "i": 67, "someField": {"a": "b"}, "someOtherField": 75}"""
    val expected = JsonUnknownExample(
      "foo",
      67,
      Map(
        "someField" -> Document.obj("a" -> Document.fromString("b")),
        "someOtherField" -> Document.fromInt(75)
      )
    )

    val res = readFromString[JsonUnknownExample](jsonString)

    assertEquals(res, expected)
  }

  test(
    "unknown field decoding: with unknown fields in payload, optional field"
  ) {
    val jsonString =
      """{"s": "foo", "i": 67, "someField": {"a": "b"}, "someOtherField": 75}"""
    val expected = JsonUnknownExampleOptional(
      "foo",
      67,
      Some(
        Map(
          "someField" -> Document.obj("a" -> Document.fromString("b")),
          "someOtherField" -> Document.fromInt(75)
        )
      )
    )

    val res = readFromString[JsonUnknownExampleOptional](jsonString)

    assertEquals(res, expected)
  }

  test("unknown field decoding: with unknow field explicitely set in payload") {
    val jsonString =
      """{"s": "foo", "i": 67, "someField": {"a": "b"}, "someOtherField": 75, "others": {}}"""
    val expected = JsonUnknownExample(
      "foo",
      67,
      Map(
        "someField" -> Document.obj("a" -> Document.fromString("b")),
        "someOtherField" -> Document.fromInt(75),
        "others" -> Document.obj()
      )
    )

    val res = readFromString[JsonUnknownExample](jsonString)

    assertEquals(res, expected)
  }

  test("unknown field encoding") {
    val in = JsonUnknownExample(
      "foo",
      67,
      Map(
        "someField" -> Document.obj("a" -> Document.fromString("b")),
        "someOtherField" -> Document.fromInt(75),
        "others" -> Document.obj()
      )
    )

    val expected = Document.obj(
      "s" -> Document.fromString("foo"),
      "i" -> Document.fromInt(67),
      "someField" -> Document.obj("a" -> Document.fromString("b")),
      "someOtherField" -> Document.fromInt(75),
      "others" -> Document.obj()
    )

    val jsonStr = writeToString[JsonUnknownExample](in)

    val doc = readFromString[Document](jsonStr)

    assertEquals(doc, expected)
  }

  case class MyDuration(a: Duration)

  object MyDuration {
    implicit val schema: Schema[MyDuration] = {
      val a = duration.required[MyDuration]("a", _.a)
      struct(a)(MyDuration.apply)
    }
  }

  case class MyTimes(
      date: LocalDate,
      time: LocalTime,
      dateTime: OffsetDateTime
  )

  object MyTimes {
    implicit val schema: Schema[MyTimes] = {
      val date = localdate.required[MyTimes]("date", _.date)
      val time = localtime.required[MyTimes]("time", _.time)
      val dateTime = offsetdatetime.required[MyTimes]("dateTime", _.dateTime)
      struct(date, time, dateTime)(MyTimes.apply)
    }
  }

  test("Duration are correctly encoded/decoded from a BigDecimal") {
    val jsonString = """{"a":86400.000000001}"""
    val input = MyDuration(1.day + 1.nano)

    val encoded = writeToString[MyDuration](input)
    val decoded = readFromString[MyDuration](jsonString)

    assertEquals(jsonString, encoded)
    assertEquals(input, decoded)
  }

  test("Time types are correctly encoded/decoded") {
    val jsonString = """{"date":"2025-08-15","time":"13:09:56","dateTime":"2025-08-15T13:09:56-07:00"}"""
    val input = MyTimes(
      LocalDate(2025, 8, 15),
      LocalTime(13, 9, 56),
      OffsetDateTime(2025, 8, 15, 13, 9, 56, 0, ZoneOffset.hours(-7))
    )

    val encoded = writeToString[MyTimes](input)
    val decoded = readFromString[MyTimes](jsonString)

    assertEquals(jsonString, encoded)
    assertEquals(input, decoded)

  }

  test("throw PayloadError for invalid LocalDate") {
    implicit val schema: Schema[LocalDate] = localdate

    try {
      readFromString[LocalDate]("\"2025-33-15\"")
      fail("Unexpected success")
    } catch {
      case PayloadError(_, expected, _) => expect.same(expected, "localDate")
    }
  }

  test("throw PayloadError for invalid LocalTime") {
    implicit val schema: Schema[LocalTime] = localtime

    try {
      readFromString[LocalTime]("\"25:09:56\"")
      fail("Unexpected success")
    } catch {
      case PayloadError(_, expected, _) => expect.same(expected, "localTime")
    }
  }

  test("throw PayloadError for invalid OffsetDateTime") {
    implicit val schema: Schema[OffsetDateTime] = offsetdatetime

    try {
      readFromString[OffsetDateTime]("\"2025-08-15T25:09:56-07:00\"")
      fail("Unexpected success")
    } catch {
      case PayloadError(_, expected, _) =>
        expect.same(expected, "offsetDateTime")
    }
  }

}
