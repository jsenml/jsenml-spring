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

package io.github.jsenml.spring.boot.autoconfigure.http.converter;

import io.github.jsenml.SenmlPack;
import io.github.jsenml.SenmlRecord;
import io.github.jsenml.cbor.SenmlCborCodec;
import io.github.jsenml.cbor.jackson.SenmlCborJacksonModule;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.core.ResolvableType;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractJacksonHttpMessageConverter;
import tools.jackson.dataformat.cbor.CBORMapper;

/**
 * HTTP message converter that reads and writes {@link SenmlPack} and {@link SenmlRecord} as {@code
 * application/senml+cbor}.
 *
 * <p>Other types are left to other converters, so registering it does not change how they handle
 * their types or their default media type.
 *
 * <p>The mapper has to know SenML, e.g. by registering a {@link SenmlCborJacksonModule}.
 */
public class SenmlCborHttpMessageConverter extends AbstractJacksonHttpMessageConverter<CBORMapper> {

  /**
   * Creates a converter with the given {@code CBORMapper}.
   *
   * @param mapper the mapper to read and write SenML CBOR with
   */
  public SenmlCborHttpMessageConverter(CBORMapper mapper) {
    super(mapper, MediaType.parseMediaType(SenmlCborCodec.MEDIA_TYPE));
  }

  /**
   * Returns whether the type is a SenML pack or record and the media type is supported.
   *
   * @param type the type to read
   * @param mediaType the media type of the body, or {@code null} if not known
   * @return {@code true} if this converter can read it
   */
  @Override
  public boolean canRead(ResolvableType type, @Nullable MediaType mediaType) {
    return SenmlTypes.isSenml(type.toClass()) && super.canRead(type, mediaType);
  }

  /**
   * Returns whether the value is a SenML pack or record and the media type is supported.
   *
   * @param type the type to write
   * @param valueClass the class of the value to write
   * @param mediaType the media type of the body, or {@code null} if not known
   * @return {@code true} if this converter can write it
   */
  @Override
  public boolean canWrite(ResolvableType type, Class<?> valueClass, @Nullable MediaType mediaType) {
    return SenmlTypes.isSenml(valueClass) && super.canWrite(type, valueClass, mediaType);
  }

  /**
   * Returns the supported media types for a SenML pack or record, and none for other types.
   *
   * @param clazz the type to read or write
   * @return the supported media types
   */
  @Override
  public List<MediaType> getSupportedMediaTypes(Class<?> clazz) {
    return SenmlTypes.isSenml(clazz) ? super.getSupportedMediaTypes(clazz) : List.of();
  }
}
