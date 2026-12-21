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

package io.github.jsenml.spring.boot.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.jsenml.SenmlPack;
import io.github.jsenml.SenmlRecord;
import io.github.jsenml.cbor.SenmlCbor;
import io.github.jsenml.cbor.SenmlCborCodec;
import io.github.jsenml.json.SenmlJson;
import io.github.jsenml.json.SenmlJsonCodec;
import io.github.jsenml.spring.boot.autoconfigure.http.converter.SenmlHttpMessageConvertersAutoConfiguration;
import io.github.jsenml.spring.boot.autoconfigure.jackson.SenmlJacksonAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.boot.restclient.autoconfigure.RestTemplateAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestOperations;
import org.springframework.web.client.RestTemplate;

/** Tests of a {@link RestOperations} built from Spring Boot's autoconfigured builder. */
@SuppressWarnings("removal")
class SenmlRestOperationsTest {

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
                  HttpMessageConvertersAutoConfiguration.class,
                  RestTemplateAutoConfiguration.class,
                  SenmlJacksonAutoConfiguration.class,
                  SenmlHttpMessageConvertersAutoConfiguration.class))
          .withUserConfiguration(RestOperationsConfiguration.class);

  @Test
  void
      givenAutoconfiguredRestTemplateBuilder_whenExchangingSenmlJson_thenWritesAndReadsSenmlJson() {
    contextRunner.run(context -> {
      RestOperations rest = context.getBean(RestOperations.class);
      MockRestServiceServer server =
          MockRestServiceServer.bindTo(context.getBean(RestTemplate.class)).build();
      byte[] json = SenmlJson.toJsonBytes(PACK);
      server
          .expect(requestTo("/packs"))
          .andExpect(content().contentType(SENML_JSON))
          .andExpect(content().bytes(json))
          .andRespond(withSuccess(json, SENML_JSON));

      SenmlPack response = rest.postForObject("/packs", entity(PACK, SENML_JSON), SenmlPack.class);

      assertThat(response).isEqualTo(PACK);
      server.verify();
    });
  }

  @Test
  void
      givenAutoconfiguredRestTemplateBuilder_whenExchangingSenmlCbor_thenWritesAndReadsSenmlCbor() {
    contextRunner.run(context -> {
      RestOperations rest = context.getBean(RestOperations.class);
      MockRestServiceServer server =
          MockRestServiceServer.bindTo(context.getBean(RestTemplate.class)).build();
      byte[] cbor = SenmlCbor.toCbor(PACK);
      server
          .expect(requestTo("/packs"))
          .andExpect(content().contentType(SENML_CBOR))
          .andExpect(content().bytes(cbor))
          .andRespond(withSuccess(cbor, SENML_CBOR));

      SenmlPack response = rest.postForObject("/packs", entity(PACK, SENML_CBOR), SenmlPack.class);

      assertThat(response).isEqualTo(PACK);
      server.verify();
    });
  }

  private static HttpEntity<SenmlPack> entity(SenmlPack pack, MediaType mediaType) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(mediaType);
    headers.setAccept(java.util.List.of(mediaType));
    return new HttpEntity<>(pack, headers);
  }

  @Configuration
  static class RestOperationsConfiguration {

    @Bean
    RestTemplate restOperations(RestTemplateBuilder builder) {
      return builder.build();
    }
  }
}
