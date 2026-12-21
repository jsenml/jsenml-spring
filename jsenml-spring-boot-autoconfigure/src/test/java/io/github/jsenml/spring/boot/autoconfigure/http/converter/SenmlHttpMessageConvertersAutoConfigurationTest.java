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

import static org.assertj.core.api.Assertions.assertThat;

import io.github.jsenml.SenmlPack;
import io.github.jsenml.SenmlRecord;
import io.github.jsenml.cbor.SenmlCbor;
import io.github.jsenml.cbor.SenmlCborCodec;
import io.github.jsenml.cbor.jackson.SenmlCborJacksonModule;
import io.github.jsenml.json.SenmlJson;
import io.github.jsenml.json.SenmlJsonCodec;
import io.github.jsenml.spring.boot.autoconfigure.SenmlPackController;
import io.github.jsenml.spring.boot.autoconfigure.SenmlProperties;
import io.github.jsenml.spring.boot.autoconfigure.gson.SenmlGsonAutoConfiguration;
import io.github.jsenml.spring.boot.autoconfigure.jackson.SenmlJacksonAutoConfiguration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.gson.autoconfigure.GsonAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.ClientHttpMessageConvertersCustomizer;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.assertj.AssertableWebApplicationContext;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.cbor.JacksonCborHttpMessageConverter;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;

class SenmlHttpMessageConvertersAutoConfigurationTest {

  private static final SenmlPack PACK =
      SenmlPack.of(
          SenmlRecord.builder()
              .name("urn:dev:ow:10e2073a01080063")
              .unit("Cel")
              .value(23.1)
              .build());

  private final WebApplicationContextRunner contextRunner =
      new WebApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  HttpMessageConvertersAutoConfiguration.class,
                  WebMvcAutoConfiguration.class,
                  SenmlHttpMessageConvertersAutoConfiguration.class))
          .withUserConfiguration(SenmlPackController.class);

  private final WebApplicationContextRunner jacksonContextRunner =
      contextRunner.withConfiguration(
          AutoConfigurations.of(
              JacksonAutoConfiguration.class, SenmlJacksonAutoConfiguration.class));

  static Stream<Arguments> jacksonRepresentations() {
    return Stream.of(
        Arguments.of(SenmlJsonCodec.MEDIA_TYPE, SenmlJson.toJsonBytes(PACK)),
        Arguments.of(SenmlCborCodec.MEDIA_TYPE, SenmlCbor.toCbor(PACK)));
  }

  @ParameterizedTest
  @MethodSource("jacksonRepresentations")
  void givenJackson_whenPostingSenmlBody_thenReadsAndWritesSenml(String mediaType, byte[] body) {
    jacksonContextRunner.run(context -> assertEcho(context, mediaType, body));
  }

  @Test
  void givenGson_whenPostingSenmlJsonBody_thenReadsAndWritesSenmlJson() {
    contextRunner
        .withConfiguration(
            AutoConfigurations.of(GsonAutoConfiguration.class, SenmlGsonAutoConfiguration.class))
        .withPropertyValues("spring.http.converters.preferred-json-mapper=gson")
        .run(
            context -> assertEcho(context, SenmlJsonCodec.MEDIA_TYPE, SenmlJson.toJsonBytes(PACK)));
  }

  @Test
  void givenJackson_whenGettingServerConverters_thenSenmlJsonThenSenmlCborThenDefaults() {
    jacksonContextRunner.run(context ->
        assertSenmlConvertersBeforeDefaults(
            context.getBean(RequestMappingHandlerAdapter.class).getMessageConverters()));
  }

  @Test
  void givenJackson_whenBuildingClientConverters_thenSenmlJsonThenSenmlCborThenDefaults() {
    jacksonContextRunner.run(context -> {
      HttpMessageConverters.ClientBuilder builder =
          HttpMessageConverters.forClient().registerDefaults();
      context
          .getBeanProvider(ClientHttpMessageConvertersCustomizer.class)
          .orderedStream()
          .forEach(customizer -> customizer.customize(builder));
      List<HttpMessageConverter<?>> converters = new ArrayList<>();
      builder.build().forEach(converters::add);

      assertSenmlConvertersBeforeDefaults(converters);
    });
  }

  @Test
  void givenJackson_whenPostingSenmlJsonBodyWithoutAccept_thenRespondsWithSenmlJson() {
    jacksonContextRunner.run(context ->
        client(context)
            .post()
            .uri(SenmlPackController.PATH)
            .contentType(MediaType.parseMediaType(SenmlJsonCodec.MEDIA_TYPE))
            .body(SenmlJson.toJsonBytes(PACK))
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentTypeCompatibleWith(MediaType.parseMediaType(SenmlJsonCodec.MEDIA_TYPE)));
  }

  @ParameterizedTest
  @MethodSource("acceptHeadersWithDefaultSenmlJson")
  void givenJackson_whenGettingSenmlPack_thenRespondsWithSenmlJsonByDefault(
      @Nullable String accept) {
    jacksonContextRunner
        .withUserConfiguration(PlainPackController.class)
        .run(context ->
            assertThat(getPlain(context, accept).getContentType())
                .isEqualTo(MediaType.parseMediaType(SenmlJsonCodec.MEDIA_TYPE)));
  }

  static Stream<@Nullable String> acceptHeadersWithDefaultSenmlJson() {
    return Stream.of(null, "*/*", "application/*", SenmlJsonCodec.MEDIA_TYPE);
  }

  @Test
  void givenJackson_whenGettingSenmlPackAcceptingSenmlCbor_thenRespondsWithSenmlCbor() {
    jacksonContextRunner
        .withUserConfiguration(PlainPackController.class)
        .run(context ->
            assertThat(getPlain(context, SenmlCborCodec.MEDIA_TYPE).getContentType())
                .isEqualTo(MediaType.parseMediaType(SenmlCborCodec.MEDIA_TYPE)));
  }

  @Test
  void givenJackson_whenGettingSenmlPackAcceptingJson_thenRespondsWithJson() {
    jacksonContextRunner
        .withUserConfiguration(PlainPackController.class)
        .run(context ->
            assertThat(getPlain(context, MediaType.APPLICATION_JSON_VALUE).getContentType())
                .isEqualTo(MediaType.APPLICATION_JSON));
  }

  @Test
  void givenJsonConverterDisabled_whenGettingSenmlPackWithoutAccept_thenRespondsWithSenmlCbor() {
    jacksonContextRunner
        .withPropertyValues(SenmlProperties.CONVERTER_JSON_ENABLED_PROPERTY + "=false")
        .withUserConfiguration(PlainPackController.class)
        .run(context -> {
          assertThat(context).doesNotHaveBean(SenmlJsonServerHttpMessageConvertersCustomizer.class);
          assertThat(context).doesNotHaveBean(SenmlJsonClientHttpMessageConvertersCustomizer.class);
          assertThat(getPlain(context, null).getContentType())
              .isEqualTo(MediaType.parseMediaType(SenmlCborCodec.MEDIA_TYPE));
        });
  }

  @Test
  void givenGsonPreferred_whenContextStarts_thenDoesNotRegisterJsonCustomizers() {
    jacksonContextRunner
        .withConfiguration(
            AutoConfigurations.of(GsonAutoConfiguration.class, SenmlGsonAutoConfiguration.class))
        .withPropertyValues("spring.http.converters.preferred-json-mapper=gson")
        .run(context -> {
          assertThat(context).doesNotHaveBean(SenmlJsonServerHttpMessageConvertersCustomizer.class);
          assertThat(context).doesNotHaveBean(SenmlJsonClientHttpMessageConvertersCustomizer.class);
        });
  }

  @Test
  void givenUserDefinedServerCustomizer_whenContextStarts_thenBacksOffOnlyServerCustomizer() {
    jacksonContextRunner
        .withUserConfiguration(CustomServerCustomizerConfiguration.class)
        .run(context -> {
          assertThat(context).hasSingleBean(SenmlCborServerHttpMessageConvertersCustomizer.class);
          assertThat(context.getBean(SenmlCborServerHttpMessageConvertersCustomizer.class))
              .isSameAs(context.getBean("senmlCborServerHttpMessageConvertersCustomizerExt"));
          assertThat(context).hasSingleBean(SenmlCborClientHttpMessageConvertersCustomizer.class);
        });
  }

  @Test
  void givenUserDefinedClientCustomizer_whenContextStarts_thenBacksOffOnlyClientCustomizer() {
    jacksonContextRunner
        .withUserConfiguration(CustomClientCustomizerConfiguration.class)
        .run(context -> {
          assertThat(context).hasSingleBean(SenmlCborClientHttpMessageConvertersCustomizer.class);
          assertThat(context.getBean(SenmlCborClientHttpMessageConvertersCustomizer.class))
              .isSameAs(context.getBean("senmlCborClientHttpMessageConvertersCustomizerExt"));
          assertThat(context).hasSingleBean(SenmlCborServerHttpMessageConvertersCustomizer.class);
        });
  }

  @Test
  void givenUserDefinedJsonServerCustomizer_whenContextStarts_thenBacksOffOnlyServerCustomizer() {
    jacksonContextRunner
        .withUserConfiguration(CustomJsonServerCustomizerConfiguration.class)
        .run(context -> {
          assertThat(context).hasSingleBean(SenmlJsonServerHttpMessageConvertersCustomizer.class);
          assertThat(context.getBean(SenmlJsonServerHttpMessageConvertersCustomizer.class))
              .isSameAs(context.getBean("senmlJsonServerHttpMessageConvertersCustomizerExt"));
          assertThat(context).hasSingleBean(SenmlJsonClientHttpMessageConvertersCustomizer.class);
        });
  }

  @Test
  void givenUserDefinedJsonClientCustomizer_whenContextStarts_thenBacksOffOnlyClientCustomizer() {
    jacksonContextRunner
        .withUserConfiguration(CustomJsonClientCustomizerConfiguration.class)
        .run(context -> {
          assertThat(context).hasSingleBean(SenmlJsonClientHttpMessageConvertersCustomizer.class);
          assertThat(context.getBean(SenmlJsonClientHttpMessageConvertersCustomizer.class))
              .isSameAs(context.getBean("senmlJsonClientHttpMessageConvertersCustomizerExt"));
          assertThat(context).hasSingleBean(SenmlJsonServerHttpMessageConvertersCustomizer.class);
        });
  }

  @Test
  void givenJsenmlCborJacksonNotOnClasspath_whenPostingSenmlCborBody_thenRespondsUnsupported() {
    jacksonContextRunner
        .withClassLoader(new FilteredClassLoader(SenmlCborJacksonModule.class))
        .run(context -> {
          assertNoCustomizers(context);
          client(context)
              .post()
              .uri(SenmlPackController.PATH)
              .contentType(MediaType.parseMediaType(SenmlCborCodec.MEDIA_TYPE))
              .body(SenmlCbor.toCbor(PACK))
              .exchange()
              .expectStatus()
              .isEqualTo(415);
        });
  }

  @Test
  void givenCborConverterDisabled_whenPostingSenmlCborBody_thenRespondsUnsupported() {
    jacksonContextRunner
        .withPropertyValues(SenmlProperties.CONVERTER_CBOR_ENABLED_PROPERTY + "=false")
        .run(context -> {
          assertNoCustomizers(context);
          assertEcho(context, SenmlJsonCodec.MEDIA_TYPE, SenmlJson.toJsonBytes(PACK));
          client(context)
              .post()
              .uri(SenmlPackController.PATH)
              .contentType(MediaType.parseMediaType(SenmlCborCodec.MEDIA_TYPE))
              .body(SenmlCbor.toCbor(PACK))
              .exchange()
              .expectStatus()
              .isEqualTo(415);
        });
  }

  @Test
  void givenJsenmlDisabled_whenContextStarts_thenDoesNotRegisterCustomizers() {
    jacksonContextRunner
        .withPropertyValues(SenmlProperties.ENABLED_PROPERTY + "=false")
        .run(SenmlHttpMessageConvertersAutoConfigurationTest::assertNoCustomizers);
  }

  private static void assertEcho(WebApplicationContext context, String mediaType, byte[] body) {
    MediaType type = MediaType.parseMediaType(mediaType);

    byte[] response =
        client(context)
            .post()
            .uri(SenmlPackController.PATH)
            .contentType(type)
            .accept(type)
            .body(body)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentTypeCompatibleWith(type)
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody();

    assertThat(response).isEqualTo(body);
  }

  private static void assertSenmlConvertersBeforeDefaults(
      List<HttpMessageConverter<?>> converters) {
    int senmlJson = indexOf(converters, SenmlJsonHttpMessageConverter.class);
    int senmlCbor = indexOf(converters, SenmlCborHttpMessageConverter.class);
    int json = indexOf(converters, JacksonJsonHttpMessageConverter.class);
    int cbor = indexOf(converters, JacksonCborHttpMessageConverter.class);

    assertThat(senmlJson).isNotNegative().isLessThan(senmlCbor);
    assertThat(senmlCbor).isLessThan(json);
    assertThat(cbor).isNotNegative();
  }

  private static int indexOf(List<HttpMessageConverter<?>> converters, Class<?> type) {
    for (int i = 0; i < converters.size(); i++) {
      if (converters.get(i).getClass() == type) {
        return i;
      }
    }
    return -1;
  }

  private static HttpHeaders getPlain(WebApplicationContext context, @Nullable String accept) {
    RestTestClient.RequestHeadersSpec<?> request =
        client(context).get().uri(PlainPackController.PATH);
    if (accept != null) {
      request = request.accept(MediaType.parseMediaType(accept));
    }
    return request.exchange().expectStatus().isOk().returnResult(byte[].class).getResponseHeaders();
  }

  private static void assertNoCustomizers(AssertableWebApplicationContext context) {
    assertThat(context).doesNotHaveBean(SenmlCborServerHttpMessageConvertersCustomizer.class);
    assertThat(context).doesNotHaveBean(SenmlCborClientHttpMessageConvertersCustomizer.class);
  }

  private static RestTestClient client(WebApplicationContext context) {
    return RestTestClient.bindToApplicationContext(context).build();
  }

  @RestController
  static class PlainPackController {

    static final String PATH = "/plain";

    @GetMapping(PATH)
    SenmlPack get() {
      return PACK;
    }
  }

  @Configuration
  static class CustomJsonServerCustomizerConfiguration {

    @Bean
    SenmlJsonServerHttpMessageConvertersCustomizer
        senmlJsonServerHttpMessageConvertersCustomizerExt() {
      return new SenmlJsonServerHttpMessageConvertersCustomizerExt();
    }
  }

  @Configuration
  static class CustomJsonClientCustomizerConfiguration {

    @Bean
    SenmlJsonClientHttpMessageConvertersCustomizer
        senmlJsonClientHttpMessageConvertersCustomizerExt() {
      return new SenmlJsonClientHttpMessageConvertersCustomizerExt();
    }
  }

  @Configuration
  static class CustomServerCustomizerConfiguration {

    @Bean
    SenmlCborServerHttpMessageConvertersCustomizer
        senmlCborServerHttpMessageConvertersCustomizerExt() {
      return new SenmlCborServerHttpMessageConvertersCustomizerExt();
    }
  }

  @Configuration
  static class CustomClientCustomizerConfiguration {

    @Bean
    SenmlCborClientHttpMessageConvertersCustomizer
        senmlCborClientHttpMessageConvertersCustomizerExt() {
      return new SenmlCborClientHttpMessageConvertersCustomizerExt();
    }
  }
}
