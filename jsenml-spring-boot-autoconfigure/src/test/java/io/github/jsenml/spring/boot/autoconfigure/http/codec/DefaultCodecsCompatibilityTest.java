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

import io.github.jsenml.SenmlPack;
import io.github.jsenml.SenmlRecord;
import io.github.jsenml.cbor.SenmlCborCodec;
import io.github.jsenml.json.SenmlJson;
import io.github.jsenml.json.SenmlJsonCodec;
import io.github.jsenml.spring.boot.autoconfigure.jackson.SenmlJacksonAutoConfiguration;
import java.nio.charset.StandardCharsets;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.codec.autoconfigure.CodecsAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.assertj.AssertableReactiveWebApplicationContext;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.webflux.autoconfigure.WebFluxAutoConfiguration;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import tools.jackson.dataformat.cbor.CBORMapper;

/** Checks that what worked without JSenML codecs still works with them. */
class DefaultCodecsCompatibilityTest {

  private static final byte[] GREETING_JSON =
      "{\"text\":\"hello\"}".getBytes(StandardCharsets.UTF_8);

  private static final MediaType SENML_JSON = MediaType.parseMediaType(SenmlJsonCodec.MEDIA_TYPE);

  private static final MediaType SENML_CBOR = MediaType.parseMediaType(SenmlCborCodec.MEDIA_TYPE);

  private static final SenmlPack PACK =
      SenmlPack.of(SenmlRecord.builder().name("urn:dev:ow:10e2073a01080063").value(23.1).build());

  private final ReactiveWebApplicationContextRunner contextRunner =
      new ReactiveWebApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  WebFluxAutoConfiguration.class,
                  CodecsAutoConfiguration.class,
                  JacksonAutoConfiguration.class,
                  SenmlJacksonAutoConfiguration.class,
                  SenmlCodecsAutoConfiguration.class))
          .withUserConfiguration(GreetingController.class, PackEchoController.class);

  @Test
  void givenJsonBody_whenPostingWithoutAccept_thenRespondsWithJson() {
    contextRunner.run(context ->
        assertGreeting(context, MediaType.APPLICATION_JSON, null, MediaType.APPLICATION_JSON));
  }

  @Test
  void givenJsonBody_whenPostingAcceptingAnything_thenRespondsWithJson() {
    contextRunner.run(context ->
        assertGreeting(
            context, MediaType.APPLICATION_JSON, MediaType.ALL, MediaType.APPLICATION_JSON));
  }

  @Test
  void givenCborBody_whenPostingAcceptingJson_thenReadsCborAndRespondsWithJson() {
    contextRunner.run(context ->
        assertGreeting(
            context,
            MediaType.APPLICATION_CBOR,
            MediaType.APPLICATION_JSON,
            MediaType.APPLICATION_JSON));
  }

  @Test
  void givenCborBody_whenPostingWithoutAccept_thenRespondsWithJson() {
    contextRunner.run(context ->
        assertGreeting(context, MediaType.APPLICATION_CBOR, null, MediaType.APPLICATION_JSON));
  }

  @Test
  void givenJsonBody_whenAcceptingSenmlCbor_thenRespondsNotAcceptable() {
    contextRunner.run(context ->
        client(context)
            .post()
            .uri(GreetingController.PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .accept(SENML_CBOR)
            .bodyValue(GREETING_JSON)
            .exchange()
            .expectStatus()
            .isEqualTo(406));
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
  void givenSenmlPack_whenPostingJsonWithoutAccept_thenRespondsWithSenmlJson() {
    contextRunner.run(
        context -> assertPackEcho(context, MediaType.APPLICATION_JSON, null, SENML_JSON));
  }

  private static void assertGreeting(
      AssertableReactiveWebApplicationContext context,
      MediaType contentType,
      @Nullable MediaType accept,
      MediaType expected) {
    byte[] body =
        MediaType.APPLICATION_CBOR.equals(contentType)
            ? new CBORMapper().writeValueAsBytes(new Greeting("hello"))
            : GREETING_JSON;
    WebTestClient.RequestBodySpec request =
        client(context).post().uri(GreetingController.PATH).contentType(contentType);
    if (accept != null) {
      request = request.accept(accept);
    }
    request
        .bodyValue(body)
        .exchange()
        .expectStatus()
        .isOk()
        .expectHeader()
        .contentTypeCompatibleWith(expected)
        .expectBody(Greeting.class)
        .isEqualTo(new Greeting("hello"));
  }

  private static void assertPackEcho(
      AssertableReactiveWebApplicationContext context,
      MediaType contentType,
      @Nullable MediaType accept,
      MediaType expected) {
    byte[] body = SenmlJson.toJsonBytes(PACK);
    WebTestClient.RequestBodySpec request =
        client(context).post().uri(PackEchoController.PATH).contentType(contentType);
    if (accept != null) {
      request = request.accept(accept);
    }
    request
        .bodyValue(body)
        .exchange()
        .expectStatus()
        .isOk()
        .expectHeader()
        .contentTypeCompatibleWith(expected)
        .expectBody(byte[].class)
        .isEqualTo(body);
  }

  private static WebTestClient client(AssertableReactiveWebApplicationContext context) {
    return WebTestClient.bindToApplicationContext(context).build();
  }

  record Greeting(String text) {}

  @RestController
  static class GreetingController {

    static final String PATH = "/greetings";

    @PostMapping(PATH)
    Mono<Greeting> echo(@RequestBody Greeting greeting) {
      return Mono.just(greeting);
    }
  }

  @RestController
  static class PackEchoController {

    static final String PATH = "/echo";

    @PostMapping(PATH)
    Mono<SenmlPack> echo(@RequestBody SenmlPack pack) {
      return Mono.just(pack);
    }
  }
}
