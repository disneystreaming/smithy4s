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

package smithy4s.json

import alloy._
import com.github.plokhotnyuk.jsoniter_scala.core.JsonCodec
import smithy.api._
import smithy4s.HintMask
import smithy4s.internals._
import smithy4s.schema.CachedSchemaCompiler
import smithy4s.schema.FieldFilter

/**
  * A codec compiler that produces jsoniter's JsonCodec
  */
// scalafmt: {maxColumn = 120}
trait JsoniterCodecCompiler extends CachedSchemaCompiler[JsonCodec] {

  /**
    * Changes the behaviour of the decoders so that they fail after
    * a certain number of elements when decoding arrays and maps. This
    * allows to protect against some DDOS attacks.
    *
    * Defaults to 1024.
    */
  def withMaxArity(max: Int): JsoniterCodecCompiler

  /**
    * Changes the behaviour of the decoders so that they fail when untagged unions are nested
    * more than a certain depth, counting the untagged unions that are decoded by trying each
    * alternative on a copy of their value.
    * Each of these levels decodes the value again, so this allows to protect against some
    * DDOS attacks.
    *
    * Defaults to 64.
    */
  def withMaxUntaggedUnionDepth(maxDepth: Int): JsoniterCodecCompiler

  /**
    * Configures the JSON encoder to use a custom [[smithy4s.schema.FieldFilter]],
    * allowing fine-grained control over which fields should be skipped during encoding.
    *
    * @param fieldFilter an instance of [[smithy4s.schema.FieldFilter]] responsible for
    *                          determining whether a given field should be rendered.
    * @return a new instance of [[JsoniterCodecCompiler]] with the specified field skipping behavior.
    */
  def withFieldFilter(fieldFilter: FieldFilter): JsoniterCodecCompiler

  /**
   * Changes the behaviour of Json decoders so that they overlook null values in collections
   * and maps. This behaviour has a performance overhead.
   *
   * Defaults to false
   */
  def withFlexibleCollectionsSupport(flexibleCollectionsSupport: Boolean): JsoniterCodecCompiler

  /**
    * Changes the behaviour of Json decoders so that they can parse Infinity/NaN values.
    * This behaviour has a performance overhead.
    */
  def withInfinitySupport(infinitySupport: Boolean): JsoniterCodecCompiler

  /**
    * Changes the hint mask with which the decoder works. Depending on the hint mask, some
    * smithy traits may be overlooked during encoding/decoding. For instance, `@jsonName`.
    */
  def withHintMask(hintMask: HintMask): JsoniterCodecCompiler

  /**
    * Enables lenient decoding of tagged unions, where unset alternatives are encoded as null
    * values in the json payload. Also ignores unrecognised union keys.
    */
  def withLenientTaggedUnionDecoding: JsoniterCodecCompiler

  /**
    * Enables lenient decoding of numeric values, where numbers may be carried by JSON strings
    * as well as JSON numbers.
    */
  def withLenientNumericDecoding: JsoniterCodecCompiler

}

object JsoniterCodecCompiler {

  val defaultMaxArity: Int = 1024

  val defaultMaxUntaggedUnionDepth: Int = 64

  val defaultHintMask: HintMask =
    HintMask(
      JsonName,
      TimestampFormat,
      Discriminated,
      Untagged,
      InputOutput,
      DiscriminatedUnionMember,
      Default,
      Required,
      Nullable,
      JsonUnknown,
      PreserveKeyOrder
    )

}
