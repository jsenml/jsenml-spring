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

package io.github.jsenml.spring.boot.autoconfigure.swagger;

import io.github.jsenml.spring.boot.autoconfigure.SenmlProperties;
import io.swagger.v3.core.converter.ModelConverter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Spring Boot autoconfiguration describing SenML packs and records in OpenAPI documents in their
 * SenML JSON representation. Active when Swagger Core is on the classpath, unless {@code
 * jsenml.enabled} is {@code false}. The converter is used by libraries that collect {@link
 * ModelConverter} beans, such as {@code springdoc-openapi}.
 */
@AutoConfiguration
@EnableConfigurationProperties(SenmlProperties.class)
@ConditionalOnBooleanProperty(name = SenmlProperties.ENABLED_PROPERTY, matchIfMissing = true)
@ConditionalOnClass(ModelConverter.class)
public final class SenmlSwaggerAutoConfiguration {

  /** Creates a new instance of this autoconfiguration. */
  public SenmlSwaggerAutoConfiguration() {}

  /**
   * Creates a {@link SenmlModelConverter}, registered as a {@link ModelConverter} bean.
   *
   * @return a new {@code SenmlModelConverter} bean
   */
  @Bean
  @ConditionalOnMissingBean(SenmlModelConverter.class)
  SenmlModelConverter senmlModelConverter() {
    return new SenmlModelConverter();
  }
}
