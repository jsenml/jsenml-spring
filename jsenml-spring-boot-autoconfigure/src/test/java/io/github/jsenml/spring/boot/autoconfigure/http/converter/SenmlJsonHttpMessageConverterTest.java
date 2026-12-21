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
import io.github.jsenml.json.SenmlJson;
import io.github.jsenml.json.SenmlJsonCodec;
import io.github.jsenml.json.jackson.SenmlJsonJacksonModule;
import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.ResolvableType;
import org.springframework.http.MediaType;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.http.MockHttpOutputMessage;
import tools.jackson.databind.json.JsonMapper;

class SenmlJsonHttpMessageConverterTest {

  private static final MediaType MEDIA = MediaType.parseMediaType(SenmlJsonCodec.MEDIA_TYPE);

  private static final SenmlRecord RECORD =
      SenmlRecord.builder().name("urn:dev:ow:10e2073a01080063").unit("Cel").value(23.1).build();

  private static final SenmlPack PACK = SenmlPack.of(RECORD);

  private static final JsonMapper SENML_JsonMapper =
      JsonMapper.builder().addModule(new SenmlJsonJacksonModule()).build();

  private final SenmlJsonHttpMessageConverter converter =
      new SenmlJsonHttpMessageConverter(SENML_JsonMapper);

  @Test
  void givenConverter_whenGettingSupportedMediaTypes_thenOnlySenmlJson() {
    assertThat(converter.getSupportedMediaTypes()).containsExactly(MEDIA);
  }

  @Test
  void givenMapper_whenGettingMapper_thenReturnsIt() {
    assertThat(converter.getMapper()).isSameAs(SENML_JsonMapper);
  }

  @ParameterizedTest
  @MethodSource("senmlTypes")
  void givenSenmlType_whenChecking_thenCanReadAndWriteSenmlJson(Class<?> type) {
    assertThat(converter.canRead(type, MEDIA)).isTrue();
    assertThat(converter.canWrite(type, MEDIA)).isTrue();
    assertThat(converter.canRead(type, null)).isTrue();
    assertThat(converter.canWrite(type, null)).isTrue();
    assertThat(converter.canRead(ResolvableType.forClass(type), MEDIA)).isTrue();
    assertThat(converter.canWrite(ResolvableType.forClass(type), type, MEDIA)).isTrue();
  }

  static Stream<Class<?>> senmlTypes() {
    return Stream.of(SenmlPack.class, SenmlRecord.class);
  }

  @Test
  void givenTypes_whenGettingSupportedMediaTypes_thenOnlySenmlTypesHaveAny() {
    assertThat(converter.getSupportedMediaTypes(SenmlPack.class)).containsExactly(MEDIA);
    assertThat(converter.getSupportedMediaTypes(SenmlRecord.class)).containsExactly(MEDIA);
    assertThat(converter.getSupportedMediaTypes(Greeting.class)).isEmpty();
    assertThat(converter.getSupportedMediaTypes(Object.class)).isEmpty();
  }

  @ParameterizedTest
  @MethodSource("otherMediaTypes")
  void givenSenmlType_whenCheckingOtherMediaType_thenCannotReadOrWrite(MediaType mediaType) {
    assertThat(converter.canRead(SenmlPack.class, mediaType)).isFalse();
    assertThat(converter.canWrite(SenmlPack.class, mediaType)).isFalse();
  }

  static Stream<MediaType> otherMediaTypes() {
    return Stream.of(MediaType.APPLICATION_JSON, MediaType.APPLICATION_CBOR, MediaType.TEXT_PLAIN);
  }

  @ParameterizedTest
  @MethodSource("otherTypes")
  void givenOtherType_whenChecking_thenCannotReadOrWrite(Class<?> type) {
    assertThat(converter.canRead(type, MEDIA)).isFalse();
    assertThat(converter.canWrite(type, MEDIA)).isFalse();
    assertThat(converter.canWrite(type, null)).isFalse();
  }

  static Stream<Class<?>> otherTypes() {
    return Stream.of(
        Object.class,
        String.class,
        byte[].class,
        List.class,
        java.util.Optional.class,
        Greeting.class);
  }

  @Test
  void givenPack_whenWriting_thenWritesSenmlJsonWithContentType() throws IOException {
    MockHttpOutputMessage output = new MockHttpOutputMessage();

    converter.write(PACK, MEDIA, output);

    assertThat(output.getBodyAsBytes()).isEqualTo(SenmlJson.toJsonBytes(PACK));
    assertThat(output.getHeaders().getContentType()).isEqualTo(MEDIA);
  }

  @Test
  void givenRecord_whenWriting_thenWritesSenmlJson() throws IOException {
    MockHttpOutputMessage output = new MockHttpOutputMessage();

    converter.write(RECORD, MEDIA, output);

    assertThat(output.getBodyAsBytes()).isEqualTo(SENML_JsonMapper.writeValueAsBytes(RECORD));
  }

  @Test
  void givenPack_whenReading_thenReturnsPack() throws IOException {
    MockHttpInputMessage input = new MockHttpInputMessage(SenmlJson.toJsonBytes(PACK));
    input.getHeaders().setContentType(MEDIA);

    assertThat(converter.read(SenmlPack.class, input)).isEqualTo(PACK);
  }

  @Test
  void givenRecord_whenReading_thenReturnsRecord() throws IOException {
    MockHttpInputMessage input =
        new MockHttpInputMessage(SENML_JsonMapper.writeValueAsBytes(RECORD));
    input.getHeaders().setContentType(MEDIA);

    assertThat(converter.read(SenmlRecord.class, input)).isEqualTo(RECORD);
  }

  record Greeting(String text) {}
}
