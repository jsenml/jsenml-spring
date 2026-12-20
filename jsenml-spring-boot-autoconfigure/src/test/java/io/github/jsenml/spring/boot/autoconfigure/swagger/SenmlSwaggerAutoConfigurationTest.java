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

import static org.assertj.core.api.Assertions.assertThat;

import io.github.jsenml.spring.boot.autoconfigure.SenmlProperties;
import io.swagger.v3.core.converter.ModelConverter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class SenmlSwaggerAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(SenmlSwaggerAutoConfiguration.class));

  @Test
  void givenSwaggerCoreOnClasspath_whenContextStarts_thenRegistersConverter() {
    contextRunner.run(context -> assertThat(context).hasSingleBean(SenmlModelConverter.class));
  }

  @Test
  void givenUserDefinedConverter_whenContextStarts_thenBacksOff() {
    contextRunner
        .withUserConfiguration(CustomConverterConfiguration.class)
        .run(context -> {
          assertThat(context).hasSingleBean(SenmlModelConverter.class);
          assertThat(context.getBean(SenmlModelConverter.class))
              .isSameAs(context.getBean("customSenmlModelConverter"));
        });
  }

  @Test
  void givenSwaggerCoreNotOnClasspath_whenContextStarts_thenDoesNotRegisterConverter() {
    contextRunner
        .withClassLoader(new FilteredClassLoader(ModelConverter.class))
        .run(context -> {
          assertThat(context).hasNotFailed();
          assertThat(context).doesNotHaveBean(SenmlModelConverter.class);
        });
  }

  @Test
  void givenJsenmlDisabled_whenContextStarts_thenDoesNotRegisterConverter() {
    contextRunner
        .withPropertyValues(SenmlProperties.ENABLED_PROPERTY + "=false")
        .run(context -> assertThat(context).doesNotHaveBean(SenmlModelConverter.class));
  }

  @Configuration
  static class CustomConverterConfiguration {

    @Bean
    SenmlModelConverter customSenmlModelConverter() {
      return new SenmlModelConverter();
    }
  }
}
