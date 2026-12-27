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

package io.github.jsenml.spring.boot.autoconfigure.jackson;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.github.jsenml.SenmlViolation;

/**
 * Jackson mix-in of {@link SenmlViolation}, so that it is serialized and deserialized as an object
 * with {@code recordIndex}, {@code code} and {@code message} properties, e.g. {@code
 * {"recordIndex":0,"code":"multiple_value_fields","message":"more than one value field"}}.
 *
 * <p>Spring Boot's mappers get it registered by {@link SenmlJsonMapperBuilderCustomizer} and {@link
 * SenmlCborMapperBuilderCustomizer}. To use it with another mapper, register it with {@code
 * addMixIn(SenmlViolation.class, SenmlViolationMixIn.class)}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({"recordIndex", "code", "message"})
public interface SenmlViolationMixIn {

  /**
   * Mirrors {@link SenmlViolation#from(int, String, String)}, marking it as the creator.
   *
   * @param recordIndex zero-based index of the offending record within the pack
   * @param code stable identifier of the rule the record breaks
   * @param message human-readable description of the rule the record breaks
   * @return new violation
   */
  @JsonCreator
  static SenmlViolation from(
      @JsonProperty("recordIndex") int recordIndex,
      @JsonProperty("code") String code,
      @JsonProperty("message") String message) {
    return SenmlViolation.from(recordIndex, code, message);
  }

  /**
   * Mirrors {@link SenmlViolation#getRecordIndex()}, naming its property explicitly.
   *
   * @return zero-based index of the offending record within the pack
   */
  @JsonProperty("recordIndex")
  int getRecordIndex();

  /**
   * Mirrors {@link SenmlViolation#getCode()}, naming its property explicitly.
   *
   * @return stable identifier of the rule the record breaks
   */
  @JsonProperty("code")
  String getCode();

  /**
   * Mirrors {@link SenmlViolation#getMessage()}, naming its property explicitly.
   *
   * @return human-readable description of the rule the record breaks
   */
  @JsonProperty("message")
  String getMessage();
}
