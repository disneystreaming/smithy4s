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

package smithy4s.benchmark

import alloy.Untagged
import org.openjdk.jmh.annotations.Benchmark
import org.openjdk.jmh.annotations.BenchmarkMode
import org.openjdk.jmh.annotations.Fork
import org.openjdk.jmh.annotations.Measurement
import org.openjdk.jmh.annotations.Mode
import org.openjdk.jmh.annotations.OutputTimeUnit
import org.openjdk.jmh.annotations.Scope
import org.openjdk.jmh.annotations.State
import org.openjdk.jmh.annotations.Warmup
import org.openjdk.jmh.infra.Blackhole
import smithy4s.Blob
import smithy4s.Schema
import smithy4s.codecs.PayloadDecoder
import smithy4s.example.CheckedOrUnchecked2
import smithy4s.example.UntaggedUnion
import smithy4s.json.internals.JsonPayloadCodecCompilerImpl

import java.util.concurrent.TimeUnit

// Untagged unions without nested untagged unions or recursion, which decode
// their alternatives from the reader's mark, and an untagged union nested in
// another one, whose alternatives decode copies of the value.
@BenchmarkMode(Array(Mode.Throughput))
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 20, time = 30, timeUnit = TimeUnit.MILLISECONDS)
@Measurement(iterations = 50, time = 30, timeUnit = TimeUnit.MILLISECONDS)
@State(Scope.Thread)
@Fork(3)
class UntaggedUnionJsonBenchmark {
  import UntaggedUnionJsonBenchmark._

  private val decoders =
    JsonPayloadCodecCompilerImpl.defaultJsonPayloadCodecCompiler.decoders

  private val structDecoder = decoders.fromSchema(Schema[UntaggedUnion])
  private val stringDecoder = decoders.fromSchema(Schema[CheckedOrUnchecked2])
  private val listDecoder = decoders.fromSchema(
    Schema
      .either(Schema.list(Schema.string), Schema.list(Schema.int))
      .addHints(Untagged())
  )

  private val nestedDecoder = decoders.fromSchema(
    Schema.either(WithB.schema, WithC.schema).addHints(Untagged())
  )

  private val structFirst = Blob("""{"three":"three_value"}""")
  private val structLast = Blob("""{"four":4}""")
  private val stringFirst = Blob("\"foo\"")
  private val stringLast = Blob("\"!@#\"")
  private val listFirst =
    Blob((1 to 1000).map(i => "\"" + i + "\"").mkString("[", ",", "]"))
  private val listLast = Blob((1 to 1000).mkString("[", ",", "]"))
  private val nestedFirst = Blob("""{"inner":1,"b":1}""")
  private val nestedLast = Blob("""{"inner":true,"c":"foo"}""")

  @Benchmark
  def structFirstAlternative(blackhole: Blackhole) =
    blackhole.consume(decode(structDecoder, structFirst))

  @Benchmark
  def structLastAlternative(blackhole: Blackhole) =
    blackhole.consume(decode(structDecoder, structLast))

  @Benchmark
  def stringFirstAlternative(blackhole: Blackhole) =
    blackhole.consume(decode(stringDecoder, stringFirst))

  @Benchmark
  def stringLastAlternative(blackhole: Blackhole) =
    blackhole.consume(decode(stringDecoder, stringLast))

  @Benchmark
  def listFirstAlternative(blackhole: Blackhole) =
    blackhole.consume(decode(listDecoder, listFirst))

  @Benchmark
  def listLastAlternative(blackhole: Blackhole) =
    blackhole.consume(decode(listDecoder, listLast))

  @Benchmark
  def nestedFirstAlternative(blackhole: Blackhole) =
    blackhole.consume(decode(nestedDecoder, nestedFirst))

  @Benchmark
  def nestedLastAlternative(blackhole: Blackhole) =
    blackhole.consume(decode(nestedDecoder, nestedLast))

  private def decode[A](decoder: PayloadDecoder[A], blob: Blob): A =
    decoder.decode(blob) match {
      case Right(value) => value
      case Left(error)  => throw error
    }

}

object UntaggedUnionJsonBenchmark {

  private val intOrBoolean: Schema[Either[Int, Boolean]] =
    Schema.either(Schema.int, Schema.boolean).addHints(Untagged())

  case class WithB(inner: Either[Int, Boolean], b: Int)
  object WithB {
    val schema: Schema[WithB] = Schema.struct(
      intOrBoolean.required[WithB]("inner", _.inner),
      Schema.int.required[WithB]("b", _.b)
    )(WithB.apply)
  }

  case class WithC(inner: Either[Int, Boolean], c: String)
  object WithC {
    val schema: Schema[WithC] = Schema.struct(
      intOrBoolean.required[WithC]("inner", _.inner),
      Schema.string.required[WithC]("c", _.c)
    )(WithC.apply)
  }

}
