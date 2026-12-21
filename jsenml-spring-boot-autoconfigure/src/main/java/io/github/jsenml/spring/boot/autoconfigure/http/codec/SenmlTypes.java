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
import org.springframework.core.ResolvableType;

final class SenmlTypes {

  static boolean isSenml(ResolvableType type) {
    Class<?> clazz = type.toClass();
    return clazz == SenmlPack.class || clazz == SenmlRecord.class;
  }

  private SenmlTypes() {}
}
