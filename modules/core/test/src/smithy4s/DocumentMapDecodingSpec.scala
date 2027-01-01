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

import scala.collection.immutable.ListMap

object DocumentMapDecodingSpec extends weaver.FunSuite {

  test("decoded maps keep the order of the document's keys") {
    // Reversed, so that the expected order isn't the sorted one.
    val keys = (0 until 1000).map(i => s"key$i").reverse.toList
    val document = Document.DObject(
      ListMap(keys.map(k => k -> Document.fromString(k)): _*)
    )
    val schema = Schema.map(Schema.string, Schema.string)

    val result = Document.Decoder.fromSchema(schema).decode(document)

    expect.same(result.map(_.keys.toList), Right(keys))
  }
}
