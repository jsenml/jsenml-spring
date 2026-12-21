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

import io.github.jsenml.cbor.jackson.SenmlCborJacksonModule;
import io.github.jsenml.json.jackson.SenmlJsonJacksonModule;
import io.github.jsenml.spring.boot.autoconfigure.SenmlProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.converter.autoconfigure.ClientHttpMessageConvertersCustomizer;
import org.springframework.boot.http.converter.autoconfigure.ServerHttpMessageConvertersCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.cbor.CBORMapper;

/**
 * Spring Boot autoconfiguration of HTTP message converters (Spring MVC, {@code RestClient}) of
 * SenML packs and records. Active when Spring Boot's HTTP message converter support is on the
 * classpath, unless {@code jsenml.enabled} is {@code false}.
 *
 * <p>An {@code application/senml+json} converter using Spring Boot's {@code JsonMapper} is added
 * when {@code jsenml-json-jackson} is on the classpath unless {@code jsenml.converter.json.enabled}
 * is {@code false}. An {@code application/senml+cbor} converter using Spring Boot's {@code
 * CBORMapper} is added after it when {@code jsenml-cbor-jackson} is on the classpath, unless {@code
 * jsenml.converter.cbor.enabled} is {@code false}.
 *
 * <p>The converters handle only SenML packs and records, so {@code application/senml+json} is their
 * default media type and {@code application/senml+cbor} is used when requested. Other types are not
 * affected.
 */
@AutoConfiguration(
    afterName = "org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration")
@EnableConfigurationProperties(SenmlProperties.class)
@ConditionalOnBooleanProperty(name = SenmlProperties.ENABLED_PROPERTY, matchIfMissing = true)
@ConditionalOnClass({
  ClientHttpMessageConvertersCustomizer.class,
  ServerHttpMessageConvertersCustomizer.class
})
public final class SenmlHttpMessageConvertersAutoConfiguration {

  /** Creates a new instance of this autoconfiguration. */
  public SenmlHttpMessageConvertersAutoConfiguration() {}

  @Configuration
  @ConditionalOnBooleanProperty(
      name = SenmlProperties.CONVERTER_JSON_ENABLED_PROPERTY,
      matchIfMissing = true)
  @ConditionalOnProperty(
      name = "spring.http.converters.preferred-json-mapper",
      havingValue = "jackson",
      matchIfMissing = true)
  @ConditionalOnClass({JsonMapper.class, SenmlJsonJacksonModule.class})
  @ConditionalOnBean(JsonMapper.class)
  static class JsonConvertersConfiguration {

    /**
     * Creates a {@link SenmlJsonServerHttpMessageConvertersCustomizer} adding the {@code
     * application/senml+json} converter of SenML packs and records to the server converters.
     *
     * @param mapper the {@code JsonMapper} to read and write SenML with
     * @return a new {@code SenmlJsonServerHttpMessageConvertersCustomizer} bean
     */
    @Bean
    @Order(1)
    @ConditionalOnMissingBean(SenmlJsonServerHttpMessageConvertersCustomizer.class)
    SenmlJsonServerHttpMessageConvertersCustomizer senmlJsonServerHttpMessageConvertersCustomizer(
        JsonMapper mapper) {
      return new SenmlJsonServerHttpMessageConvertersCustomizer(mapper);
    }

    /**
     * Creates a {@link SenmlJsonClientHttpMessageConvertersCustomizer} adding the {@code
     * application/senml+json} converter of SenML packs and records to the client converters.
     *
     * @param mapper the {@code JsonMapper} to read and write SenML with
     * @return a new {@code SenmlJsonClientHttpMessageConvertersCustomizer} bean
     */
    @Bean
    @Order(1)
    @ConditionalOnMissingBean(SenmlJsonClientHttpMessageConvertersCustomizer.class)
    SenmlJsonClientHttpMessageConvertersCustomizer senmlJsonClientHttpMessageConvertersCustomizer(
        JsonMapper mapper) {
      return new SenmlJsonClientHttpMessageConvertersCustomizer(mapper);
    }
  }

  @Configuration
  @ConditionalOnBooleanProperty(
      name = SenmlProperties.CONVERTER_CBOR_ENABLED_PROPERTY,
      matchIfMissing = true)
  @ConditionalOnClass({CBORMapper.class, SenmlCborJacksonModule.class})
  @ConditionalOnBean(CBORMapper.class)
  static class CborConvertersConfiguration {

    /**
     * Creates a {@link SenmlCborServerHttpMessageConvertersCustomizer} adding the {@code
     * application/senml+cbor} converter of SenML packs and records to the server converters.
     *
     * @param mapper the {@code CBORMapper} to read and write SenML with
     * @return a new {@code SenmlCborServerHttpMessageConvertersCustomizer} bean
     */
    @Bean
    @Order(2)
    @ConditionalOnMissingBean(SenmlCborServerHttpMessageConvertersCustomizer.class)
    SenmlCborServerHttpMessageConvertersCustomizer senmlCborServerHttpMessageConvertersCustomizer(
        CBORMapper mapper) {
      return new SenmlCborServerHttpMessageConvertersCustomizer(mapper);
    }

    /**
     * Creates a {@link SenmlCborClientHttpMessageConvertersCustomizer} adding the {@code
     * application/senml+cbor} converter of SenML packs and records to the client converters.
     *
     * @param mapper the {@code CBORMapper} to read and write SenML with
     * @return a new {@code SenmlCborClientHttpMessageConvertersCustomizer} bean
     */
    @Bean
    @Order(2)
    @ConditionalOnMissingBean(SenmlCborClientHttpMessageConvertersCustomizer.class)
    SenmlCborClientHttpMessageConvertersCustomizer senmlCborClientHttpMessageConvertersCustomizer(
        CBORMapper mapper) {
      return new SenmlCborClientHttpMessageConvertersCustomizer(mapper);
    }
  }
}
