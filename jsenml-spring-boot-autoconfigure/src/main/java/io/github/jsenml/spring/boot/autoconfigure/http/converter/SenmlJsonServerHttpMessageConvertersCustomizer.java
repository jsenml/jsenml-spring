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

import org.springframework.boot.http.converter.autoconfigure.ServerHttpMessageConvertersCustomizer;
import org.springframework.http.converter.HttpMessageConverters.ServerBuilder;
import tools.jackson.databind.json.JsonMapper;

/**
 * Customizes Spring Boot's server HTTP message converters by adding an {@code
 * application/senml+json} converter for SenML packs and records, so that it is their default media
 * type. Other types are not affected.
 *
 * <p>Spring Boot registers it as a bean, define a bean of this type to replace it.
 */
public class SenmlJsonServerHttpMessageConvertersCustomizer
    implements ServerHttpMessageConvertersCustomizer {

  private final JsonMapper mapper;

  /**
   * Creates a customizer adding a converter that uses the given mapper.
   *
   * @param mapper the mapper to read and write SenML JSON with
   */
  public SenmlJsonServerHttpMessageConvertersCustomizer(JsonMapper mapper) {
    this.mapper = mapper;
  }

  /**
   * Adds the {@code application/senml+json} converter.
   *
   * @param builder the builder to customize
   */
  @Override
  public void customize(ServerBuilder builder) {
    builder.addCustomConverter(new SenmlJsonHttpMessageConverter(mapper));
  }
}
