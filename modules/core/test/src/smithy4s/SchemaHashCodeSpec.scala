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

object SchemaHashCodeSpec extends weaver.FunSuite {

  private def nested: Schema[Map[String, List[Option[Int]]]] =
    Schema.map(Schema.string, Schema.list(Schema.option(Schema.int)))

  test("structurally equal schemas have equal hash codes") {
    val one = nested
    val two = nested
    expect(one ne two) &&
    expect(one == two) &&
    expect(one.hashCode == two.hashCode)
  }

  test("schemas with different hints have different hash codes") {
    val one = Schema.list(Schema.string)
    val two = one.addHints(smithy.api.Documentation("docs"))
    expect(one != two) &&
    expect(one.hashCode != two.hashCode)
  }
}
