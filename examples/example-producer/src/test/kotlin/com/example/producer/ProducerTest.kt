package com.example.producer

import io.github.jsenml.json.SenmlJson
import java.net.URI
import java.time.Duration
import java.time.Instant
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

class ProducerTest {

  @Test
  fun `given format only when parsing options then uses defaults`() {
    assertEquals(
        ProducerOptions(
            SenmlFormat.CBOR,
            URI.create("http://localhost:8080/packs"),
            10,
            Duration.ofSeconds(1),
        ),
        ProducerOptions.parse(arrayOf("CBOR")),
    )
  }

  @Test
  fun `given all options when parsing options then reads them`() {
    val options =
        ProducerOptions.parse(
            arrayOf("--url=http://example.com/packs", "cbor", "--count=3", "--interval-ms=50"),
        )

    assertEquals(
        ProducerOptions(
            SenmlFormat.CBOR,
            URI.create("http://example.com/packs"),
            3,
            Duration.ofMillis(50),
        ),
        options,
    )
  }

  @Test
  fun `given missing or unknown format when parsing options then throws`() {
    assertFailsWith<IllegalArgumentException> { ProducerOptions.parse(arrayOf("--count=3")) }
    assertFailsWith<IllegalArgumentException> { ProducerOptions.parse(arrayOf("yaml")) }
    assertFailsWith<IllegalArgumentException> { ProducerOptions.parse(arrayOf("json", "--speed=1")) }
  }

  @Test
  fun `given random pack when resolving then records are valid and absolute`() {
    val now = Instant.ofEpochSecond(1700000000)

    val resolved = randomPack("urn:dev:producer:0001:", now, Random(42)).resolve()

    assertEquals(
        listOf(
            "urn:dev:producer:0001:temperature",
            "urn:dev:producer:0001:humidity",
            "urn:dev:producer:0001:door",
        ),
        resolved.map { it.name },
    )
    assertEquals(listOf(1.7e9, 1.7e9, 1.7e9), resolved.map { it.time })
  }

  @ParameterizedTest
  @EnumSource(SenmlFormat::class)
  fun `given random pack when encoding in every format then round trips through json`(
      format: SenmlFormat,
  ) {
    val pack = randomPack("urn:dev:producer:0001:", Instant.now(), Random(42))

    assertTrue(format.encode(pack).isNotEmpty())
    assertEquals(pack, SenmlJson.fromJson(SenmlJson.toJson(pack)))
  }
}
