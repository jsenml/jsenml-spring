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
import io.github.jsenml.cbor.SenmlCborCodec;
import io.github.jsenml.json.SenmlJson;
import io.github.jsenml.json.SenmlJsonCodec;
import io.github.jsenml.spring.boot.autoconfigure.jackson.SenmlJacksonAutoConfiguration;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.converter.autoconfigure.ClientHttpMessageConvertersCustomizer;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;
import tools.jackson.dataformat.cbor.CBORMapper;

/** Checks that what worked without JSenML converters still works with them. */
class DefaultConvertersCompatibilityTest {

  private static final byte[] GREETING_JSON =
      "{\"text\":\"hello\"}".getBytes(StandardCharsets.UTF_8);

  private static final MediaType SENML_JSON = MediaType.parseMediaType(SenmlJsonCodec.MEDIA_TYPE);

  private static final MediaType SENML_CBOR = MediaType.parseMediaType(SenmlCborCodec.MEDIA_TYPE);

  private static final SenmlPack PACK =
      SenmlPack.of(SenmlRecord.builder().name("urn:dev:ow:10e2073a01080063").value(23.1).build());

  private final WebApplicationContextRunner contextRunner =
      new WebApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  HttpMessageConvertersAutoConfiguration.class,
                  WebMvcAutoConfiguration.class,
                  JacksonAutoConfiguration.class,
                  SenmlJacksonAutoConfiguration.class,
                  SenmlHttpMessageConvertersAutoConfiguration.class))
          .withUserConfiguration(GreetingController.class, PackEchoController.class);

  @Test
  void givenJsonBody_whenPostingWithoutAccept_thenRespondsWithJson() {
    contextRunner.run(context ->
        assertGreeting(
            context, MediaType.APPLICATION_JSON, null, GREETING_JSON, MediaType.APPLICATION_JSON));
  }

  @Test
  void givenJsonBody_whenPostingAcceptingAnything_thenRespondsWithJson() {
    contextRunner.run(context ->
        assertGreeting(
            context,
            MediaType.APPLICATION_JSON,
            MediaType.ALL,
            GREETING_JSON,
            MediaType.APPLICATION_JSON));
  }

  @Test
  void givenCborBody_whenPostingAcceptingCbor_thenRespondsWithCbor() {
    contextRunner.run(context ->
        assertGreeting(
            context,
            MediaType.APPLICATION_CBOR,
            MediaType.APPLICATION_CBOR,
            new CBORMapper().writeValueAsBytes(new Greeting("hello")),
            MediaType.APPLICATION_CBOR));
  }

  @Test
  void givenCborBody_whenPostingWithoutAccept_thenRespondsWithJson() {
    contextRunner.run(context ->
        assertGreeting(
            context,
            MediaType.APPLICATION_CBOR,
            null,
            new CBORMapper().writeValueAsBytes(new Greeting("hello")),
            MediaType.APPLICATION_JSON));
  }

  @Test
  void givenJsonBody_whenAcceptingSenmlCbor_thenRespondsNotAcceptable() {
    contextRunner.run(context ->
        client(context)
            .post()
            .uri(GreetingController.PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .accept(SENML_CBOR)
            .body(GREETING_JSON)
            .exchange()
            .expectStatus()
            .isEqualTo(406));
  }

  @Test
  void givenSenmlPack_whenPostingJsonWithoutAccept_thenRespondsWithSenmlJson() {
    contextRunner.run(
        context -> assertPackEcho(context, MediaType.APPLICATION_JSON, null, SENML_JSON));
  }

  @Test
  void givenSenmlPack_whenPostingJsonAcceptingJson_thenRespondsWithJson() {
    contextRunner.run(context ->
        assertPackEcho(
            context,
            MediaType.APPLICATION_JSON,
            MediaType.APPLICATION_JSON,
            MediaType.APPLICATION_JSON));
  }

  @Test
  void givenSenmlPack_whenPostingSenmlJsonWithoutAccept_thenRespondsWithSenmlJson() {
    contextRunner.run(context -> assertPackEcho(context, SENML_JSON, null, SENML_JSON));
  }

  @Test
  void givenOtherType_whenGettingSupportedMediaTypes_thenServerConvertersOfferNoSenml() {
    contextRunner.run(context ->
        assertThat(
                supportedMediaTypes(
                    context.getBean(RequestMappingHandlerAdapter.class).getMessageConverters(),
                    Greeting.class))
            .first()
            .isEqualTo(MediaType.APPLICATION_JSON));
  }

  @Test
  void givenOtherType_whenGettingSupportedMediaTypes_thenNoConverterOffersSenml() {
    contextRunner.run(context -> {
      List<HttpMessageConverter<?>> server =
          context.getBean(RequestMappingHandlerAdapter.class).getMessageConverters();
      HttpMessageConverters.ClientBuilder builder =
          HttpMessageConverters.forClient().registerDefaults();
      context
          .getBeanProvider(ClientHttpMessageConvertersCustomizer.class)
          .orderedStream()
          .forEach(customizer -> customizer.customize(builder));
      List<HttpMessageConverter<?>> client = new ArrayList<>();
      builder.build().forEach(client::add);

      assertThat(supportedMediaTypes(server, Greeting.class))
          .noneMatch(DefaultConvertersCompatibilityTest::isSenml);
      assertThat(supportedMediaTypes(client, Greeting.class))
          .noneMatch(DefaultConvertersCompatibilityTest::isSenml);
    });
  }

  private static void assertGreeting(
      WebApplicationContext context,
      MediaType contentType,
      @Nullable MediaType accept,
      byte[] body,
      MediaType expected) {
    RestTestClient.RequestBodySpec request =
        client(context).post().uri(GreetingController.PATH).contentType(contentType);
    if (accept != null) {
      request = request.accept(accept);
    }
    byte[] response =
        request
            .body(body)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentTypeCompatibleWith(expected)
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody();

    assertThat(Objects.requireNonNull(response)).isNotEmpty();
    assertThat(read(expected, response)).isEqualTo(new Greeting("hello"));
  }

  private static void assertPackEcho(
      WebApplicationContext context,
      MediaType contentType,
      @Nullable MediaType accept,
      MediaType expected) {
    byte[] body = SenmlJson.toJsonBytes(PACK);
    RestTestClient.RequestBodySpec request =
        client(context).post().uri(PackEchoController.PATH).contentType(contentType);
    if (accept != null) {
      request = request.accept(accept);
    }
    request
        .body(body)
        .exchange()
        .expectStatus()
        .isOk()
        .expectHeader()
        .contentTypeCompatibleWith(expected)
        .expectBody(byte[].class)
        .isEqualTo(body);
  }

  private static Greeting read(MediaType mediaType, byte[] body) {
    if (MediaType.APPLICATION_CBOR.isCompatibleWith(mediaType)) {
      return new CBORMapper().readValue(body, Greeting.class);
    }
    return tools.jackson.databind.json.JsonMapper.shared().readValue(body, Greeting.class);
  }

  private static List<MediaType> supportedMediaTypes(
      List<HttpMessageConverter<?>> converters, Class<?> type) {
    List<MediaType> mediaTypes = new ArrayList<>();
    converters.forEach(converter -> mediaTypes.addAll(converter.getSupportedMediaTypes(type)));
    return mediaTypes;
  }

  private static boolean isSenml(MediaType mediaType) {
    return mediaType.getSubtype().startsWith("senml+");
  }

  private static RestTestClient client(WebApplicationContext context) {
    return RestTestClient.bindToApplicationContext(context).build();
  }

  record Greeting(String text) {}

  @RestController
  static class GreetingController {

    static final String PATH = "/greetings";

    @PostMapping(PATH)
    Greeting echo(@RequestBody Greeting greeting) {
      return greeting;
    }
  }

  @RestController
  static class PackEchoController {

    static final String PATH = "/echo";

    @PostMapping(PATH)
    SenmlPack echo(@RequestBody SenmlPack pack) {
      return pack;
    }
  }
}
