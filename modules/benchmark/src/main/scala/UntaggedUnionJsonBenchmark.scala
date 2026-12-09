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

// Untagged unions without nested untagged unions or recursion.
@BenchmarkMode(Array(Mode.Throughput))
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 20, time = 30, timeUnit = TimeUnit.MILLISECONDS)
@Measurement(iterations = 50, time = 30, timeUnit = TimeUnit.MILLISECONDS)
@State(Scope.Thread)
@Fork(3)
class UntaggedUnionJsonBenchmark {
  private val decoders =
    JsonPayloadCodecCompilerImpl.defaultJsonPayloadCodecCompiler.decoders

  private val structDecoder = decoders.fromSchema(Schema[UntaggedUnion])
  private val stringDecoder = decoders.fromSchema(Schema[CheckedOrUnchecked2])
  private val listDecoder = decoders.fromSchema(
    Schema
      .either(Schema.list(Schema.string), Schema.list(Schema.int))
      .addHints(Untagged())
  )

  private val structFirst = Blob("""{"three":"three_value"}""")
  private val structLast = Blob("""{"four":4}""")
  private val stringFirst = Blob("\"foo\"")
  private val stringLast = Blob("\"!@#\"")
  private val listFirst =
    Blob((1 to 1000).map(i => "\"" + i + "\"").mkString("[", ",", "]"))
  private val listLast = Blob((1 to 1000).mkString("[", ",", "]"))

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

  private def decode[A](decoder: PayloadDecoder[A], blob: Blob): A =
    decoder.decode(blob) match {
      case Right(value) => value
      case Left(error)  => throw error
    }

}
