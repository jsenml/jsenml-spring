package com.example.webflux

import io.github.jsenml.cbor.SenmlCborCodec
import io.github.jsenml.cbor.jackson.JacksonSenmlCborCodec
import io.github.jsenml.json.SenmlJsonCodec
import io.github.jsenml.SenmlPack
import io.github.jsenml.SenmlRecord
import kotlin.test.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.http.MediaType
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.web.reactive.server.WebTestClient

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class WebFluxApplicationTest(@Autowired context: ApplicationContext) {

  private val client = WebTestClient.bindToApplicationContext(context).build()

  @Test
  fun `given packs in every format when posting them then get returns all records as json`() {
    val cbor =
        JacksonSenmlCborCodec()
            .encode(
                SenmlPack.of(
                  SenmlRecord.builder()
                      .baseName("urn:dev:example:")
                      .baseTime(1700000000)
                      .name("humidity")
                      .unit("%RH")
                      .value(40)
                      .build(),
                ),
            )

    post(
        SenmlJsonCodec.MEDIA_TYPE,
        """[{"bn":"urn:dev:example:","bt":1700000000,"n":"temp","u":"Cel","v":21.5}]""",
    )
    post(SenmlCborCodec.MEDIA_TYPE, cbor)

    client
        .get()
        .uri("/packs")
        .accept(SENML_JSON)
        .exchange()
        .expectStatus()
        .isOk()
        .expectHeader()
        .contentTypeCompatibleWith(SENML_JSON)
        .expectBody()
        .json(
            """
            [
              {"n":"urn:dev:example:temp","u":"Cel","t":1700000000,"v":21.5},
              {"n":"urn:dev:example:humidity","u":"%RH","t":1700000000,"v":40}
            ]
            """,
        )
  }

  @Test
  fun `given stored pack when getting it as cbor then returns its records`() {
    post(SenmlJsonCodec.MEDIA_TYPE, """[{"n":"urn:dev:example:temp","t":1700000000,"v":21.5}]""")
    val expected = SenmlPack.of(
      SenmlRecord.builder()
          .name("urn:dev:example:temp")
          .time(1700000000)
          .value(21.5)
          .build(),
    )

    assertEquals(expected, JacksonSenmlCborCodec().decode(get(SenmlCborCodec.MEDIA_TYPE)))
  }

  @Test
  fun `given stored pack when deleting then get returns no records`() {
    post(SenmlJsonCodec.MEDIA_TYPE, """[{"n":"urn:dev:example:temp","t":1700000000,"v":21.5}]""")

    client.delete().uri("/packs").exchange().expectStatus().isNoContent()

    client
        .get()
        .uri("/packs")
        .accept(SENML_JSON)
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .json("[]")
  }

  @Test
  fun `given pack without name when posting then rejects it`() {
    client
        .post()
        .uri("/packs")
        .contentType(SENML_JSON)
        .bodyValue("""[{"v":1}]""")
        .exchange()
        .expectStatus()
        .isBadRequest()
  }

  @Test
  fun `given index when getting then redirects to swagger ui`() {
    client
        .get()
        .uri("/")
        .exchange()
        .expectStatus()
        .isFound()
        .expectHeader()
        .location(IndexController.SWAGGER_UI)
  }

  @Test
  fun `given swagger ui path when getting then redirects to swagger ui resources`() {
    client.get().uri(IndexController.SWAGGER_UI).exchange().expectStatus().is3xxRedirection()
  }

  @Test
  fun `given invalid data value when posting then rejects it as bad request`() {
    client
        .post()
        .uri("/packs")
        .contentType(SENML_JSON)
        .bodyValue("""[{"n":"a","t":1700000000,"vd":"!!!"}]""")
        .exchange()
        .expectStatus()
        .isBadRequest()
  }

  @Test
  fun `given springdoc when getting api docs then describes senml schemas`() {
    client
        .get()
        .uri("/v3/api-docs")
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.components.schemas.SenmlPack.items")
        .exists()
  }

  private fun get(mediaType: String): ByteArray {
    val type = MediaType.parseMediaType(mediaType)
    return client
        .get()
        .uri("/packs")
        .accept(type)
        .exchange()
        .expectStatus()
        .isOk()
        .expectHeader()
        .contentTypeCompatibleWith(type)
        .expectBody(ByteArray::class.java)
        .returnResult()
        .responseBody!!
  }

  private fun post(mediaType: String, body: Any) {
    client
        .post()
        .uri("/packs")
        .contentType(MediaType.parseMediaType(mediaType))
        .bodyValue(body)
        .exchange()
        .expectStatus()
        .isNoContent()
  }

  companion object {
    private val SENML_JSON = MediaType.parseMediaType(SenmlJsonCodec.MEDIA_TYPE)
  }
}
