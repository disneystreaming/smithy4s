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

import scala.collection.immutable.ArraySeq

private[smithy4s] trait ScalaCompat {

  private[smithy4s] def unsafeWrapArray[A](array: Array[A]): IndexedSeq[A] =
    ArraySeq.unsafeWrapArray(array)

  // Insertion-ordered map builder with effectively constant-time inserts
  // (`ListMap`'s builder is O(n) per insert, which is quadratic for large maps).
  private[smithy4s] def orderedMapBuilder[K, V]
      : scala.collection.mutable.Builder[(K, V), Map[K, V]] =
    scala.collection.immutable.VectorMap.newBuilder[K, V]

}
