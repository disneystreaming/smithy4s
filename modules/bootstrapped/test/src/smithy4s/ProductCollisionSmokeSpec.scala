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

import munit._
import smithy4s.example.ProductCollision

class ProductCollisionSmokeSpec() extends FunSuite {
  test(
    "Members colliding with scala.Product methods keep their name on the wire"
  ) {
    val value = ProductCollision(
      _productArity = 42,
      _productElementNames = "names",
      _productIterator = "iterator",
      _productPrefix = "prefix"
    )
    val document = Document.obj(
      "productArity" -> Document.fromInt(42),
      "productElementNames" -> Document.fromString("names"),
      "productIterator" -> Document.fromString("iterator"),
      "productPrefix" -> Document.fromString("prefix")
    )

    assertEquals(value.productArity, 4)
    assertEquals(value.productPrefix, "ProductCollision")
    assertEquals(Document.encode(value), document)
    assertEquals(Document.decode[ProductCollision](document), Right(value))
  }
}
