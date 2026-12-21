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

import static org.assertj.core.api.Assertions.assertThat;

import io.github.jsenml.SenmlPack;
import io.github.jsenml.SenmlRecord;
import io.github.jsenml.cbor.SenmlCbor;
import io.github.jsenml.cbor.SenmlCborCodec;
import io.github.jsenml.json.SenmlJson;
import io.github.jsenml.json.SenmlJsonCodec;
import io.github.jsenml.spring.boot.autoconfigure.SenmlProperties;
import io.github.jsenml.spring.boot.autoconfigure.jackson.SenmlJacksonAutoConfiguration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.codec.CodecCustomizer;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.HandlerStrategies;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.cbor.CBORMapper;

class SenmlCodecsAutoConfigurationTest {

  private static final MediaType SENML_JSON = MediaType.parseMediaType(SenmlJsonCodec.MEDIA_TYPE);

  private static final MediaType SENML_CBOR = MediaType.parseMediaType(SenmlCborCodec.MEDIA_TYPE);

  private static final SenmlPack PACK =
      SenmlPack.of(
          SenmlRecord.builder()
              .name("urn:dev:ow:10e2073a01080063")
              .unit("Cel")
              .value(23.1)
              .build());

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  JacksonAutoConfiguration.class,
                  SenmlJacksonAutoConfiguration.class,
                  SenmlCodecsAutoConfiguration.class));

  @Test
  void givenJackson_whenContextStarts_thenRegistersJsonThenCborCustomizer() {
    contextRunner.run(context -> {
      assertThat(context).hasSingleBean(SenmlJsonCodecCustomizer.class);
      assertThat(context).hasSingleBean(SenmlCborCodecCustomizer.class);
      assertThat(context.getBeanProvider(CodecCustomizer.class).orderedStream())
          .hasExactlyElementsOfTypes(
              SenmlJsonCodecCustomizer.class, SenmlCborCodecCustomizer.class);
    });
  }

  @Test
  void givenJenmlDisabled_whenContextStarts_thenDoesNotRegisterCustomizers() {
    contextRunner
        .withPropertyValues(SenmlProperties.ENABLED_PROPERTY + "=false")
        .run(SenmlCodecsAutoConfigurationTest::assertNoCustomizers);
  }

  @Test
  void givenCodecsDisabled_whenContextStarts_thenDoesNotRegisterTheirCustomizers() {
    contextRunner
        .withPropertyValues(
            SenmlProperties.CONVERTER_JSON_ENABLED_PROPERTY + "=false",
            SenmlProperties.CONVERTER_CBOR_ENABLED_PROPERTY + "=false")
        .run(SenmlCodecsAutoConfigurationTest::assertNoCustomizers);
  }

  @Test
  void givenGsonPreferred_whenContextStarts_thenDoesNotRegisterJsonCustomizer() {
    contextRunner
        .withPropertyValues("spring.http.codecs.preferred-json-mapper=gson")
        .run(context -> {
          assertThat(context).doesNotHaveBean(SenmlJsonCodecCustomizer.class);
          assertThat(context).hasSingleBean(SenmlCborCodecCustomizer.class);
        });
  }

  @Test
  void givenUserDefinedCustomizers_whenContextStarts_thenBackOff() {
    contextRunner
        .withUserConfiguration(CustomCustomizersConfiguration.class)
        .run(context -> {
          assertThat(context).hasSingleBean(SenmlJsonCodecCustomizer.class);
          assertThat(context.getBean(SenmlJsonCodecCustomizer.class))
              .isSameAs(context.getBean("senmlJsonCodecCustomizerExt"));
          assertThat(context).hasSingleBean(SenmlCborCodecCustomizer.class);
          assertThat(context.getBean(SenmlCborCodecCustomizer.class))
              .isSameAs(context.getBean("senmlCborCodecCustomizerExt"));
        });
  }

  @Test
  void givenCodecs_whenRequestingWithoutAccept_thenRespondsWithSenmlJson() {
    contextRunner.run(context ->
        client(context)
            .post()
            .uri("/packs")
            .contentType(SENML_JSON)
            .bodyValue(SenmlJson.toJsonBytes(PACK))
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentTypeCompatibleWith(SENML_JSON)
            .expectBody(byte[].class)
            .isEqualTo(SenmlJson.toJsonBytes(PACK)));
  }

  @Test
  void givenCodecs_whenAcceptingSenmlCbor_thenReadsAndWritesSenmlCbor() {
    contextRunner.run(context ->
        client(context)
            .post()
            .uri("/packs")
            .contentType(SENML_CBOR)
            .accept(SENML_CBOR)
            .bodyValue(SenmlCbor.toCbor(PACK))
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentTypeCompatibleWith(SENML_CBOR)
            .expectBody(byte[].class)
            .isEqualTo(SenmlCbor.toCbor(PACK)));
  }

  @Test
  void givenCodecs_whenAcceptingJson_thenRespondsWithJson() {
    contextRunner.run(context ->
        client(context)
            .post()
            .uri("/packs")
            .contentType(SENML_JSON)
            .accept(MediaType.APPLICATION_JSON)
            .bodyValue(SenmlJson.toJsonBytes(PACK))
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
  }

  private static void assertNoCustomizers(AssertableApplicationContext context) {
    assertThat(context).doesNotHaveBean(SenmlJsonCodecCustomizer.class);
    assertThat(context).doesNotHaveBean(SenmlCborCodecCustomizer.class);
  }

  private static WebTestClient client(AssertableApplicationContext context) {
    HandlerStrategies strategies =
        HandlerStrategies.builder()
            .codecs((ServerCodecConfigurer configurer) ->
                context
                    .getBeanProvider(CodecCustomizer.class)
                    .orderedStream()
                    .forEach(customizer -> customizer.customize(configurer)))
            .build();
    RouterFunction<ServerResponse> route =
        RouterFunctions.route()
            .POST(
                "/packs",
                request -> {
                  List<MediaType> accept = request.headers().asHttpHeaders().getAccept();
                  ServerResponse.BodyBuilder response = ServerResponse.ok();
                  if (!accept.isEmpty()) {
                    response = response.contentType(accept.get(0));
                  }
                  return response.body(request.bodyToMono(SenmlPack.class), SenmlPack.class);
                })
            .build();
    return WebTestClient.bindToRouterFunction(route).handlerStrategies(strategies).build();
  }

  @Configuration
  static class CustomCustomizersConfiguration {

    @Bean
    SenmlJsonCodecCustomizer senmlJsonCodecCustomizerExt() {
      return new SenmlJsonCodecCustomizer(JsonMapper.shared());
    }

    @Bean
    SenmlCborCodecCustomizer senmlCborCodecCustomizerExt() {
      return new SenmlCborCodecCustomizer(CBORMapper.shared());
    }
  }
}
