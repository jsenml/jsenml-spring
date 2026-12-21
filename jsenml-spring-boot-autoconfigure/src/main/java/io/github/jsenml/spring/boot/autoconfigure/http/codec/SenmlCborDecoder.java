/*
 * Copyright 2026-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.jsenml.spring.boot.autoconfigure.http.codec;

import io.github.jsenml.cbor.SenmlCborCodec;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.core.ResolvableType;
import org.springframework.http.MediaType;
import org.springframework.http.codec.cbor.JacksonCborDecoder;
import org.springframework.util.MimeType;
import tools.jackson.dataformat.cbor.CBORMapper;

/**
 * Decoder that decodes {@link io.github.jsenml.SenmlPack} and {@link io.github.jsenml.SenmlRecord}
 * as {@code application/senml+cbor}.
 *
 * <p>Other types are left to other codecs, so registering it does not change how they handle their
 * types or their default media type.
 */
public class SenmlCborDecoder extends JacksonCborDecoder {

  /**
   * Creates a decoder with the given mapper.
   *
   * @param mapper the mapper to use, which has to know SenML
   */
  public SenmlCborDecoder(CBORMapper mapper) {
    super(mapper, MediaType.parseMediaType(SenmlCborCodec.MEDIA_TYPE));
  }

  /**
   * Returns whether the type is a SenML pack or record and the media type is supported.
   *
   * @param elementType the type to decode
   * @param mimeType the media type of the body, or {@code null} if not known
   * @return {@code true} if this decoder can decode it
   */
  @Override
  public boolean canDecode(ResolvableType elementType, @Nullable MimeType mimeType) {
    return SenmlTypes.isSenml(elementType) && super.canDecode(elementType, mimeType);
  }

  /**
   * Returns the decodable media types for a SenML pack or record, and none for other types.
   *
   * @param targetType the type to decode
   * @return the decodable media types
   */
  @Override
  public List<MimeType> getDecodableMimeTypes(ResolvableType targetType) {
    return SenmlTypes.isSenml(targetType) ? super.getDecodableMimeTypes(targetType) : List.of();
  }
}
