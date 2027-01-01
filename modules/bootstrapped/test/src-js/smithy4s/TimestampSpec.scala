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

import org.scalacheck.Gen.Choose
import org.scalacheck._
import smithy.api.TimestampFormat
import scalajs.js.Date
import org.scalacheck.Prop._
import smithy4s.time.Timestamp

class TimestampSpec() extends munit.FunSuite with munit.ScalaCheckSuite {

  private implicit val arbDate: Arbitrary[Date] = {
    implicit val c: Choose[Date] =
      Choose.xmap[Long, Date](
        x => {
          // The 0 there is the key, which sets the date to the epoch
          val date = new Date(0)
          date.setUTCSeconds(
            (x % 2000000000).toDouble + ((x % 1000).toDouble / 1000)
          )
          date
        },
        x => (x.valueOf() / 1000).toLong
      )
    Arbitrary(
      Gen.choose[Date](
        {
          // The 0 there is the key, which sets the date to the epoch
          val date = new Date(0)
          date.setUTCSeconds(-6.21672192e10)
          date
        }, {
          // The 0 there is the key, which sets the date to the epoch
          val date = new Date(0)
          date.setUTCSeconds(2.53402300799e11)
          date
        }
      )
    )
  }

  property("Converts from/to Date") {
    forAll { (i: Date) =>
      val epochSecond = (i.valueOf() / 1000).toLong
      val nano = (i.valueOf() % 1000).toInt * 1000000
      val ts = Timestamp(epochSecond, nano)
      val d = ts.toDate
      val ts2 = Timestamp.fromDate(d)
      expect.same(d.toString, i.toString)
      expect.same(ts, ts2)
    }
  }

  property("Converts to/from DATE_TIME format") {
    forAll { (i: Date) =>
      val epochSecond = (i.valueOf() / 1000).toLong
      val nano = (i.valueOf() % 1000).toInt * 1000000
      val ts = Timestamp(epochSecond, nano)
      val formatted = ts.formatDateTime
      val parsed = Timestamp.parse(formatted, TimestampFormat.DATE_TIME)
      expect.same(formatted, i.toISOString().replace(".000", ""))
      expect.same(parsed, Some(ts))
    }
  }

  property("Converts from DATE_TIME format with timezone offset") {
    forAll { (i: Date, o: Int) =>
      val totalOffset = Math.abs(o % 64800)
      val offsetHours = totalOffset / 3600
      val offsetMinutes = (totalOffset % 3600) / 60
      val offsetSeconds = totalOffset % 60
      val epochSecond = (i.valueOf() / 1000).toLong
      val nano = (i.valueOf() % 1000).toInt * 1000000
      val formatted = Timestamp(epochSecond, nano).formatDateTime
        .dropRight(1) + {
        if (offsetSeconds == 0)
          f"${if (o >= 0) "+" else "-"}$offsetHours%02d:$offsetMinutes%02d"
        else
          f"${if (o >= 0) "+" else "-"}$offsetHours%02d:$offsetMinutes%02d:$offsetSeconds%02d"
      }
      val ts = Timestamp(
        epochSecond + {
          if (o >= 0) -totalOffset
          else totalOffset
        },
        nano
      )
      val parsed = Timestamp.parse(formatted, TimestampFormat.DATE_TIME)
      expect.same(parsed, Some(ts))
    }
  }

  property("Converts to/from HTTP_DATE format") {
    forAll { (i: Date) =>
      val epochSecond = (i.valueOf() / 1000).toLong
      val nano = (i.valueOf() % 1000).toInt * 1000000
      val ts = Timestamp(epochSecond, nano)
      val formatted = ts.formatHttpDate
      val parsed = Timestamp.parse(formatted, TimestampFormat.HTTP_DATE)
      expect.same(formatted, i.toUTCString())
      expect.same(parsed, Some(ts))
    }
  }

  property("Converts to/from EPOCH_SECONDS format") {
    forAll { (i: Date) =>
      val epochSecond = (i.valueOf() / 1000).toLong
      val nano = (i.valueOf() % 1000).toInt * 1000000
      val ts = Timestamp(epochSecond, nano)
      val formatted = ts.formatEpochSeconds
      val parsed = Timestamp.parse(formatted, TimestampFormat.EPOCH_SECONDS)
      val expected =
        if (nano != 0) {
          var s = s"$epochSecond.${nano + 1000000000}".replace(".1", ".")
          if (s.endsWith("000")) s = s.substring(0, s.length - 3)
          if (s.endsWith("000")) s = s.substring(0, s.length - 3)
          s
        } else epochSecond.toString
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

  property("Converts to concise date format") {
    forAll { (i: Date) =>
      val epochSecond = (i.valueOf() / 1000).toLong
      val nano = (i.valueOf() % 1000).toInt * 1000000
      val ts = Timestamp(epochSecond, nano)
      val formatted = ts.conciseDate
      val year = i.getUTCFullYear().toInt
      val month = i.getUTCMonth().toInt + 1 // in js month is 0-11
      val date = i.getUTCDate().toInt
      val expected = f"$year%04d$month%02d$date%02d"
      expect.same(formatted, expected)
    }
  }

  property("Converts to concise date time format") {
    forAll { (i: Date) =>
      val epochSecond = (i.valueOf() / 1000).toLong
      val nano = (i.valueOf() % 1000).toInt * 1000000
      val ts = Timestamp(epochSecond = epochSecond, nano = nano)
      val formatted = ts.conciseDateTime
      val year = i.getUTCFullYear().toInt
      val month = i.getUTCMonth().toInt + 1 // in js month is 0-11
      val date = i.getUTCDate().toInt
      val hours = i.getUTCHours().toInt
      val minutes = i.getUTCMinutes().toInt
      val seconds = i.getUTCSeconds().toInt
      val expected =
        f"$year%04d$month%02d$date%02dT$hours%02d$minutes%02d$seconds%02dZ"
      expect.same(formatted, expected)
    }
  }

  property("Converts from date time format without seconds") {
    forAll { (i: Date) =>
      val year = i.getUTCFullYear().toInt
      val month = i.getUTCMonth().toInt + 1 // in js month is 0-11
      val date = i.getUTCDate().toInt
      val hours = i.getUTCHours().toInt
      val minutes = i.getUTCMinutes().toInt
      val str = f"$year%04d-$month%02d-$date%02dT$hours%02d:$minutes%02dZ"
      val parsed = Timestamp.parse(str, TimestampFormat.DATE_TIME)
      val expected = Timestamp(
        year = year,
        month = month,
        day = date,
        hour = hours,
        minute = minutes,
        second = 0,
        nano = 0
      )
      expect.same(parsed, Some(expected))
    }
  }

  property("Convert to/from epoch milliseconds") {
    forAll { (d: Date) =>
      val epochMilli = d.valueOf().toLong
      val ts = Timestamp.fromDate(d)
      val tsEpochMilli = ts.epochMilli
      val tsFromEpochMilli = Timestamp.fromEpochMilli(epochMilli)
      expect.same(tsEpochMilli, epochMilli)
      expect.same(tsFromEpochMilli, ts)
    }
  }

  property("Truncate to milliseconds precision") {
    forAll { (d: Date) =>
      val epochMilli = d.valueOf().toLong
      val ts = Timestamp.fromDate(d).truncateToMillis

      val strippedDate = new Date(0)
      strippedDate.setUTCMilliseconds(epochMilli)
      val tsFromStrippedDate = Timestamp.fromDate(strippedDate)

      expect.same(ts, tsFromStrippedDate)
    }
  }

  property("Truncate to seconds precision") {
    forAll { (d: Date) =>
      val epochSecond = (d.valueOf() / 1000).toLong
      val ts = Timestamp.fromDate(d).truncateToMillis

      val strippedDate = new Date(0)
      strippedDate.setUTCSeconds(epochSecond)
      val tsFromStrippedDate = Timestamp.fromDate(strippedDate)

      expect.same(ts, tsFromStrippedDate)
    }
  }
}
