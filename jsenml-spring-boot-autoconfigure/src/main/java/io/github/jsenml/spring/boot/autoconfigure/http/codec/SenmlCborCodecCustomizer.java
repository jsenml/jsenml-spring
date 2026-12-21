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

import org.springframework.boot.http.codec.CodecCustomizer;
import org.springframework.http.codec.CodecConfigurer;
import tools.jackson.dataformat.cbor.CBORMapper;

/**
 * Customizes Spring Boot's HTTP codecs (Spring WebFlux, {@code WebClient}) by adding {@code
 * application/senml+cbor} codecs of SenML packs and records. Other types are not affected.
 *
 * <p>Spring Boot registers it as a bean, define a bean of this type to replace it.
 */
public class SenmlCborCodecCustomizer implements CodecCustomizer {

  private final CBORMapper mapper;

  /**
   * Creates a customizer adding codecs that use the given mapper.
   *
   * @param mapper the mapper to read and write SenML CBOR with
   */
  public SenmlCborCodecCustomizer(CBORMapper mapper) {
    this.mapper = mapper;
  }

  /**
   * Adds the {@code application/senml+cbor} codecs.
   *
   * @param configurer the configurer to customize
   */
  @Override
  public void customize(CodecConfigurer configurer) {
    configurer.customCodecs().register(new SenmlCborDecoder(mapper));
    configurer.customCodecs().register(new SenmlCborEncoder(mapper));
  }
}
