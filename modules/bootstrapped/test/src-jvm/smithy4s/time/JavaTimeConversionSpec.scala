/*
 *  Copyright 2021-2027 Disney Streaming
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

package smithy4s.time

import java.time.{
  LocalDateTime => JLocalDateTime,
  LocalTime => JLocalTime,
  OffsetDateTime => JOffsetDateTime,
  ZoneOffset => JZoneOffset
}
import munit._
import org.scalacheck.Gen
import org.scalacheck.Prop._
import smithy4s.expect

class JavaTimeConversionSpec() extends FunSuite with ScalaCheckSuite {

  private val genNano: Gen[Int] =
    Gen.oneOf(Gen.const(0), Gen.choose(0, 999999999))

  private val genJLocalTime: Gen[JLocalTime] =
    for {
      secondOfDay <- Gen.choose(0, 86399)
      nano <- genNano
    } yield JLocalTime.ofSecondOfDay(secondOfDay.toLong).withNano(nano)

  // Local date-times within the years 0 to 9999 that smithy4s supports,
  // at any offset java.time accepts
  private val genJOffsetDateTime: Gen[JOffsetDateTime] =
    for {
      localEpochSecond <- Gen.choose(-62167219200L, 253402300799L)
      nano <- genNano
      offsetSeconds <- Gen.oneOf(
        Gen.const(0),
        Gen.choose(-18, 18).map(_ * 3600),
        Gen.choose(-18 * 3600, 18 * 3600)
      )
    } yield JLocalDateTime
      .ofEpochSecond(localEpochSecond, nano, JZoneOffset.UTC)
      .atOffset(JZoneOffset.ofTotalSeconds(offsetSeconds))

  test("LocalTime.fromJava keeps the hour and the minute") {
    val expected = LocalTime(13, 26, 51, 123456789)
    val actual = LocalTime.fromJava(JLocalTime.of(13, 26, 51, 123456789))

    expect.same(actual, expected)
    expect.same(actual.toString, "13:26:51.123456789")
  }

  test("LocalTime#toJava keeps the hour and the minute") {
    expect.same(
      LocalTime(13, 26, 51, 123456789).toJava,
      JLocalTime.of(13, 26, 51, 123456789)
    )
  }

  property("LocalTime converts from/to java.time.LocalTime") {
    forAll(genJLocalTime) { (jlt: JLocalTime) =>
      val lt = LocalTime.fromJava(jlt)
      expect.same(lt.toNanoOfDay, jlt.toNanoOfDay)
      expect.same(lt.toJava, jlt)
      expect.same(LocalTime.fromJava(lt.toJava), lt)
    }
  }

  test("OffsetDateTime.toJava keeps the local date-time and the offset") {
    val positive =
      OffsetDateTime(2025, 8, 15, 20, 26, 51, 0, ZoneOffset.hours(2))
    val negative =
      OffsetDateTime(2025, 8, 15, 20, 26, 51, 0, ZoneOffset.minutes(-330))

    expect.same(
      OffsetDateTime.toJava(positive),
      JOffsetDateTime.parse("2025-08-15T20:26:51+02:00")
    )
    expect.same(
      OffsetDateTime.toJava(negative),
      JOffsetDateTime.parse("2025-08-15T20:26:51-05:30")
    )
  }

  test("OffsetDateTime.fromJava keeps the local date-time and the offset") {
    expect.same(
      OffsetDateTime.fromJava(
        JOffsetDateTime.parse("2025-08-15T20:26:51+02:00")
      ),
      OffsetDateTime(2025, 8, 15, 20, 26, 51, 0, ZoneOffset.hours(2))
    )
  }

  property("OffsetDateTime converts from/to java.time.OffsetDateTime") {
    forAll(genJOffsetDateTime) { (jodt: JOffsetDateTime) =>
      val odt = OffsetDateTime.fromJava(jodt)
      expect.same(odt.offset.seconds, jodt.getOffset.getTotalSeconds)
      expect.same(OffsetDateTime.toJava(odt), jodt)
      expect.same(OffsetDateTime.fromJava(OffsetDateTime.toJava(odt)), odt)
    }
  }

}
