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

import cats.Show
import org.scalacheck.Gen.Choose
import org.scalacheck._
import smithy.api.TimestampFormat
import java.time.{OffsetDateTime => JOffsetDateTime, _}
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.scalacheck.Prop._
import smithy4s.time.Timestamp

class TimestampSpec() extends munit.FunSuite with munit.ScalaCheckSuite {

  private implicit val arbInstant: Arbitrary[Instant] = {
    implicit val c: Choose[Instant] =
      Choose.xmap[Long, Instant](
        x =>
          Instant.ofEpochSecond(
            x % 2000000000, {
              x & 3 match {
                case 0 => 0
                case 1 => x % 1000 * 1000000
                case 2 => x % 1000000 * 1000
                case _ => x % 1000000000
              }
            }
          ),
        x => x.getEpochSecond
      )
    Arbitrary(
      Gen.choose[Instant](
        Instant.ofEpochSecond(-62167219200L),
        Instant.ofEpochSecond(253402300799L)
      )
    )
  }

  private implicit val showInstant: Show[Instant] = Show.fromToString
  private val imfDateFormatter = DateTimeFormatter
    .ofPattern("EEE, dd MMM yyyy HH:mm:ss.SSSSSSSSS 'GMT'", Locale.ENGLISH)
    .withZone(ZoneId.of("GMT"))

  property("Converts from/to Instant") {
    forAll { (i: Instant) =>
      val ts = Timestamp(i.getEpochSecond, i.getNano)
      val i2 = ts.toInstant
      val ts2 = Timestamp.fromInstant(i2)
      expect.same(i2, i)
      expect.same(ts2, ts)
    }
  }

  property("Converts from/to OffsetDateTime") {
    forAll { (i: Instant) =>
      val odt = JOffsetDateTime.ofInstant(i, ZoneOffset.UTC)
      val ts = Timestamp.fromOffsetDateTime(odt)
      val odt2 = ts.toOffsetDateTime
      val ts2 = Timestamp.fromOffsetDateTime(odt)
      expect.same(odt2, odt)
      expect.same(ts2, ts)
    }
  }

  property("Converts to/from DATE_TIME format") {
    forAll { (i: Instant) =>
      val ts = Timestamp(i.getEpochSecond, i.getNano)
      val formatted = ts.formatDateTime
      val parsed = Timestamp.parse(formatted, TimestampFormat.DATE_TIME)
      expect.same(formatted, i.toString)
      expect.same(parsed, Some(ts))
    }
  }

  property("Converts from DATE_TIME format with timezone offset") {
    forAll { (i: Instant, o: Int) =>
      val totalOffset = Math.abs(o % 64800)
      val offsetHours = totalOffset / 3600
      val offsetMinutes = (totalOffset % 3600) / 60
      val offsetSeconds = totalOffset % 60
      val formatted = Timestamp(i.getEpochSecond, i.getNano).formatDateTime
        .dropRight(1) + {
        if (offsetSeconds == 0)
          f"${if (o >= 0) "+" else "-"}$offsetHours%02d:$offsetMinutes%02d"
        else
          f"${if (o >= 0) "+" else "-"}$offsetHours%02d:$offsetMinutes%02d:$offsetSeconds%02d"
      }
      val ts = Timestamp(
        i.getEpochSecond + {
          if (o >= 0) -totalOffset
          else totalOffset
        },
        i.getNano
      )
      val parsed = Timestamp.parse(formatted, TimestampFormat.DATE_TIME)
      expect.same(parsed, Some(ts))
    }
  }

  property("Converts to/from HTTP_DATE format") {
    forAll { (i: Instant) =>
      val ts = Timestamp(i.getEpochSecond, i.getNano)
      val formatted = ts.formatHttpDate
      val parsed = Timestamp.parse(formatted, TimestampFormat.HTTP_DATE)
      val expected = imfDateFormatter
        .format(i)
        .replace("000 GMT", " GMT")
        .replace("000 GMT", " GMT")
        .replace(".000 GMT", " GMT")
      expect.same(formatted, expected)
      expect.same(parsed, Some(ts))
    }
  }

  property("Converts to/from EPOCH_SECONDS format") {
    forAll { (i: Instant) =>
      val ts = Timestamp(i.getEpochSecond, i.getNano)
      val formatted = ts.formatEpochSeconds
      val parsed = Timestamp.parse(formatted, TimestampFormat.EPOCH_SECONDS)
      val expected =
        if (i.getNano != 0) {
          var s =
            s"${i.getEpochSecond}.${i.getNano + 1000000000}".replace(".1", ".")
          if (s.endsWith("000")) s = s.substring(0, s.length - 3)
          if (s.endsWith("000")) s = s.substring(0, s.length - 3)
          s
        } else i.getEpochSecond.toString
      expect.same(formatted, expected)
      expect.same(parsed, Some(ts))
    }
  }

  property("Parse EPOCH_SECONDS format with invalid input") {
    forAll(Gen.alphaStr) { (str: String) =>
      val parsed = Timestamp.parse(str + "X", TimestampFormat.EPOCH_SECONDS)
      expect.same(parsed, None)
    }
  }

  test("Parse EPOCH_SECONDS format rejects malformed numbers") {
    List(
      "1X",
      "1.5X",
      "1 ",
      " 1",
      "12345-",
      "1.",
      "1.1234567891",
      "1,5",
      "1e3",
      "-",
      "-.5",
      ".5",
      ""
    ).foreach { str =>
      val parsed = Timestamp.parse(str, TimestampFormat.EPOCH_SECONDS)
      expect.same(parsed, None)
    }
  }

  property("Parse EPOCH_SECONDS format with a trailing invalid character") {
    val trailing = Gen.oneOf(
      Gen.alphaChar,
      Gen.oneOf(' ', '-', '+', '.', ',', ':', 'Z', '\n')
    )
    val number = for {
      seconds <- Gen.choose(-62167219200L, 253402300799L)
      fraction <- Gen.oneOf(
        Gen.const(""),
        Gen
          .choose(1, 9)
          .flatMap(Gen.listOfN(_, Gen.numChar))
          .map("." + _.mkString)
      )
    } yield s"$seconds$fraction"
    forAll(number, trailing) { (str: String, c: Char) =>
      expect(Timestamp.parse(str, TimestampFormat.EPOCH_SECONDS).isDefined)
      val parsed = Timestamp.parse(str + c, TimestampFormat.EPOCH_SECONDS)
      expect.same(parsed, None)
    }
  }

  property("Parse EPOCH_SECONDS format with too many decimals") {
    forAll { (i: Int) =>
      val str = s"$i.${i % 1000}.${i % 1000}"
      val parsed = Timestamp.parse(str, TimestampFormat.EPOCH_SECONDS)
      expect.same(parsed, None)
    }
  }

  private val conciseDateFormatter = DateTimeFormatter
    .ofPattern("yyyyMMdd", Locale.ENGLISH)
    .withZone(ZoneOffset.UTC)

  private val conciseDateTimeFormatter = DateTimeFormatter
    .ofPattern("yyyyMMdd'T'HHmmssX", Locale.ENGLISH)
    .withZone(ZoneOffset.UTC)

  private val dateTimeWithoutSecondsFormatter = DateTimeFormatter
    .ofPattern("yyyy-MM-dd'T'HH:mmX", Locale.ENGLISH)
    .withZone(ZoneOffset.UTC)

  property("Converts to concise date format") {
    forAll { (i: Instant) =>
      val ts = Timestamp(i.getEpochSecond, i.getNano)
      val formatted = ts.conciseDate
      val expected = conciseDateFormatter.format(i)
      expect.same(formatted, expected)
    }
  }

  property("Converts to concise date time format") {
    forAll { (i: Instant) =>
      val ts = Timestamp(i.getEpochSecond, i.getNano)
      val formatted = ts.conciseDateTime
      val expected = conciseDateTimeFormatter.format(i)
      expect.same(formatted, expected)
    }
  }

  property("Converts from date time format without seconds") {
    forAll { (i: Instant) =>
      val str = dateTimeWithoutSecondsFormatter.format(i)
      val parsed = Timestamp.parse(str, TimestampFormat.DATE_TIME)
      val zdt = i.atZone(ZoneOffset.UTC)
      val expected = Timestamp(
        year = zdt.getYear(),
        month = zdt.getMonthValue(),
        day = zdt.getDayOfMonth(),
        hour = zdt.getHour(),
        minute = zdt.getMinute(),
        second = 0,
        nano = 0
      )
      expect.same(parsed, Some(expected))
    }
  }

  property("Convert to/from epoch milliseconds") {
    forAll { (i: Instant) =>
      val ts = Timestamp.fromInstant(i)
      val epochMilli = i.toEpochMilli()
      val tsEpochMilli = ts.epochMilli

      expect.same(tsEpochMilli, epochMilli)

      val strippedInstant = Instant.ofEpochMilli(i.toEpochMilli)
      val tsFromStrippedInstant = Timestamp.fromInstant(strippedInstant)
      val tsFromEpochMilli = Timestamp.fromEpochMilli(epochMilli)

      expect.same(tsFromEpochMilli, tsFromStrippedInstant)
    }
  }

  property("Truncate to milliseconds precision") {
    forAll { (i: Instant) =>
      val ts = Timestamp.fromInstant(i).truncateToMillis
      val strippedInstant = Instant.ofEpochMilli(i.toEpochMilli)
      val tsFromStrippedInstant = Timestamp.fromInstant(strippedInstant)

      expect.same(ts, tsFromStrippedInstant)
    }
  }

  property("Truncate to seconds precision") {
    forAll { (i: Instant) =>
      val ts = Timestamp.fromInstant(i).truncateToSeconds
      val tsFromStrippedInstant = Timestamp.fromEpochSecond(i.getEpochSecond)

      expect.same(ts, tsFromStrippedInstant)
    }
  }
}
