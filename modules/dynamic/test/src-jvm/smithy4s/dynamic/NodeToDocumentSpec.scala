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

package smithy4s.dynamic

import smithy4s.Document
import software.amazon.smithy.model.node.Node
import software.amazon.smithy.model.node.ObjectNode

class NodeToDocumentSpec() extends munit.FunSuite {

  test("Object members keep their order") {
    // Reversed, so that the expected order isn't the sorted one.
    val keys = (0 until 1000).map(i => s"key$i").reverse.toList
    val node = keys
      .foldLeft(ObjectNode.builder())((b, k) => b.withMember(k, Node.from(k)))
      .build()

    NodeToDocument(node) match {
      case Document.DObject(fields) => assertEquals(fields.keys.toList, keys)
      case other                    => fail(s"Expected an object, got $other")
    }
  }
}
