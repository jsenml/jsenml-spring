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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.jsenml.SenmlPack;
import io.github.jsenml.SenmlRecord;
import io.github.jsenml.cbor.SenmlCbor;
import io.github.jsenml.cbor.SenmlCborCodec;
import io.github.jsenml.cbor.jackson.SenmlCborJacksonModule;
import io.github.jsenml.json.SenmlJson;
import io.github.jsenml.json.SenmlJsonCodec;
import io.github.jsenml.json.jackson.SenmlJsonJacksonModule;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;
import org.springframework.core.codec.Decoder;
import org.springframework.core.codec.Encoder;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.MediaType;
import org.springframework.util.MimeType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.cbor.CBORMapper;

class SenmlCodecsTest {

  private static final MimeType SENML_JSON = MediaType.parseMediaType(SenmlJsonCodec.MEDIA_TYPE);

  private static final MimeType SENML_CBOR = MediaType.parseMediaType(SenmlCborCodec.MEDIA_TYPE);

  private static final SenmlRecord RECORD =
      SenmlRecord.builder().name("urn:dev:ow:10e2073a01080063").unit("Cel").value(23.1).build();

  private static final SenmlPack PACK = SenmlPack.of(RECORD);

  private static final ResolvableType PACK_TYPE = ResolvableType.forClass(SenmlPack.class);

  private static final ResolvableType RECORD_TYPE = ResolvableType.forClass(SenmlRecord.class);

  private static final JsonMapper JSON_MAPPER =
      JsonMapper.builder().addModule(new SenmlJsonJacksonModule()).build();

  private static final CBORMapper CBOR_MAPPER =
      CBORMapper.builder().addModule(new SenmlCborJacksonModule()).build();

  private static final DefaultDataBufferFactory FACTORY = DefaultDataBufferFactory.sharedInstance;

  private final SenmlJsonDecoder jsonDecoder = new SenmlJsonDecoder(JSON_MAPPER);

  private final SenmlJsonEncoder jsonEncoder = new SenmlJsonEncoder(JSON_MAPPER);

  private final SenmlCborDecoder cborDecoder = new SenmlCborDecoder(CBOR_MAPPER);

  private final SenmlCborEncoder cborEncoder = new SenmlCborEncoder(CBOR_MAPPER);

  @Test
  void givenCodecs_whenGettingMimeTypes_thenOnlySenmlOnes() {
    assertThat(jsonDecoder.getDecodableMimeTypes()).containsExactly(SENML_JSON);
    assertThat(jsonEncoder.getEncodableMimeTypes()).containsExactly(SENML_JSON);
    assertThat(cborDecoder.getDecodableMimeTypes()).containsExactly(SENML_CBOR);
    assertThat(cborEncoder.getEncodableMimeTypes()).containsExactly(SENML_CBOR);
  }

  @Test
  void givenSenmlTypes_whenChecking_thenCodecsHandleThemInTheirMimeType() {
    for (ResolvableType type : List.of(PACK_TYPE, RECORD_TYPE)) {
      assertThat(jsonDecoder.canDecode(type, SENML_JSON)).isTrue();
      assertThat(jsonEncoder.canEncode(type, SENML_JSON)).isTrue();
      assertThat(jsonEncoder.canEncode(type, null)).isTrue();
      assertThat(cborDecoder.canDecode(type, SENML_CBOR)).isTrue();
      assertThat(cborEncoder.canEncode(type, SENML_CBOR)).isTrue();
      assertThat(cborEncoder.canEncode(type, null)).isTrue();
    }
  }

  @Test
  void givenSenmlTypes_whenCheckingOtherMimeTypes_thenCodecsDoNotHandleThem() {
    for (MimeType mimeType : List.of(MediaType.APPLICATION_JSON, MediaType.APPLICATION_CBOR)) {
      assertThat(jsonDecoder.canDecode(PACK_TYPE, mimeType)).isFalse();
      assertThat(jsonEncoder.canEncode(PACK_TYPE, mimeType)).isFalse();
      assertThat(cborDecoder.canDecode(PACK_TYPE, mimeType)).isFalse();
      assertThat(cborEncoder.canEncode(PACK_TYPE, mimeType)).isFalse();
    }
    assertThat(jsonEncoder.canEncode(PACK_TYPE, SENML_CBOR)).isFalse();
    assertThat(cborEncoder.canEncode(PACK_TYPE, SENML_JSON)).isFalse();
  }

  @Test
  void givenOtherTypes_whenChecking_thenCodecsDoNotHandleThem() {
    for (Class<?> type : List.of(Object.class, String.class, List.class, Optional.class)) {
      ResolvableType resolvable = ResolvableType.forClass(type);
      assertThat(jsonDecoder.canDecode(resolvable, SENML_JSON)).isFalse();
      assertThat(jsonEncoder.canEncode(resolvable, SENML_JSON)).isFalse();
      assertThat(jsonEncoder.canEncode(resolvable, null)).isFalse();
      assertThat(cborDecoder.canDecode(resolvable, SENML_CBOR)).isFalse();
      assertThat(cborEncoder.canEncode(resolvable, SENML_CBOR)).isFalse();
      assertThat(cborEncoder.canEncode(resolvable, null)).isFalse();
    }
  }

  @Test
  void givenTypes_whenGettingMimeTypes_thenSenmlOnesOnlyForSenmlTypes() {
    ResolvableType other = ResolvableType.forClass(Object.class);

    assertThat(jsonDecoder.getDecodableMimeTypes(PACK_TYPE)).containsExactly(SENML_JSON);
    assertThat(jsonEncoder.getEncodableMimeTypes(RECORD_TYPE)).containsExactly(SENML_JSON);
    assertThat(cborDecoder.getDecodableMimeTypes(PACK_TYPE)).containsExactly(SENML_CBOR);
    assertThat(cborEncoder.getEncodableMimeTypes(RECORD_TYPE)).containsExactly(SENML_CBOR);
    assertThat(jsonDecoder.getDecodableMimeTypes(other)).isEmpty();
    assertThat(jsonEncoder.getEncodableMimeTypes(other)).isEmpty();
    assertThat(cborDecoder.getDecodableMimeTypes(other)).isEmpty();
    assertThat(cborEncoder.getEncodableMimeTypes(other)).isEmpty();
  }

  @Test
  void givenPack_whenEncodingJson_thenWritesSenmlJson() {
    assertThat(encode(jsonEncoder, PACK, PACK_TYPE, SENML_JSON))
        .isEqualTo(SenmlJson.toJsonBytes(PACK));
  }

  @Test
  void givenPack_whenEncodingCborAsMono_thenWritesSenmlCbor() {
    assertThat(encode(cborEncoder, PACK, PACK_TYPE, SENML_CBOR)).isEqualTo(SenmlCbor.toCbor(PACK));
  }

  @Test
  void givenRecord_whenEncodingCborAsMono_thenWritesSenmlCbor() {
    assertThat(encode(cborEncoder, RECORD, RECORD_TYPE, SENML_CBOR))
        .isEqualTo(CBOR_MAPPER.writeValueAsBytes(RECORD));
  }

  @Test
  void givenFlux_whenEncodingCbor_thenRejectsStreamEncoding() {
    assertThatThrownBy(
            () -> cborEncoder.encode(Flux.just(RECORD), FACTORY, RECORD_TYPE, SENML_CBOR, null))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void givenSenmlJson_whenDecodingPack_thenReturnsPack() {
    assertThat(decode(jsonDecoder, SenmlJson.toJsonBytes(PACK), PACK_TYPE, SENML_JSON))
        .isEqualTo(PACK);
  }

  @Test
  void givenSenmlCbor_whenDecodingPack_thenReturnsPack() {
    assertThat(decode(cborDecoder, SenmlCbor.toCbor(PACK), PACK_TYPE, SENML_CBOR)).isEqualTo(PACK);
  }

  @Test
  void givenSenmlCbor_whenDecodingRecord_thenReturnsRecord() {
    assertThat(decode(cborDecoder, CBOR_MAPPER.writeValueAsBytes(RECORD), RECORD_TYPE, SENML_CBOR))
        .isEqualTo(RECORD);
  }

  private static <T> byte[] encode(
      Encoder<T> encoder, T value, ResolvableType type, MimeType mimeType) {
    DataBuffer buffer =
        Objects.requireNonNull(
            encoder.encode(Mono.just(value), FACTORY, type, mimeType, null).blockFirst());
    byte[] bytes = new byte[buffer.readableByteCount()];
    buffer.read(bytes);
    DataBufferUtils.release(buffer);
    return bytes;
  }

  private static Object decode(
      Decoder<?> decoder, byte[] bytes, ResolvableType type, MimeType mimeType) {
    return Objects.requireNonNull(
        decoder.decodeToMono(Mono.just(FACTORY.wrap(bytes)), type, mimeType, null).block());
  }
}
