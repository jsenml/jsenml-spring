package com.example.webmvc

import io.github.jsenml.SenmlPack
import io.github.jsenml.SenmlRecord
import io.github.jsenml.SenmlViolationException
import io.github.jsenml.cbor.SenmlCborCodec
import io.github.jsenml.json.SenmlJsonCodec
import io.swagger.v3.oas.annotations.Hidden
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.stereotype.Component
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

fun main(args: Array<String>) {
  runApplication<WebMvcApplication>(*args)
}

/** Example application accepting SenML packs in JSON and CBOR. */
@SpringBootApplication //
class WebMvcApplication

/** In-memory store of resolved records received in all packs, whatever their format. */
@Component
class SenmlStore {

  private val records = mutableListOf<SenmlRecord>()

  @Synchronized
  fun add(pack: SenmlPack) {
    records += pack.resolve()
  }

  @Synchronized //
  fun all(): SenmlPack = SenmlPack.of(records.toList())

  @Synchronized //
  fun clear() = records.clear()
}

/**
 * Accepts SenML packs in JSON and CBOR, each with its own handler, returns all stored records in
 * the format requested by `Accept` (SenML JSON by default), whatever format they were received in,
 * or clears them.
 */
@RestController
@RequestMapping("/packs")
class SenmlController(private val store: SenmlStore) {

  private val log = LoggerFactory.getLogger(javaClass)

  @PostMapping(consumes = [SenmlJsonCodec.MEDIA_TYPE])
  @ResponseStatus(HttpStatus.NO_CONTENT)
  fun addJson(@RequestBody pack: SenmlPack) = add(pack, "JSON")

  @PostMapping(consumes = [SenmlCborCodec.MEDIA_TYPE])
  @ResponseStatus(HttpStatus.NO_CONTENT)
  fun addCbor(@RequestBody pack: SenmlPack) = add(pack, "CBOR")

  @GetMapping(
      produces = [SenmlJsonCodec.MEDIA_TYPE, SenmlCborCodec.MEDIA_TYPE],
  )
  fun all(): SenmlPack {
    val pack = store.all()
    log.info("Returning {} records", pack.size())
    return pack
  }

  @DeleteMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  fun clear() {
    store.clear()
    log.info("Cleared all records")
  }

  @ExceptionHandler(SenmlViolationException::class)
  fun handleViolations(e: SenmlViolationException): ProblemDetail {
    log.warn("Rejected pack: {}", e.message)
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.message)
  }

  private fun add(pack: SenmlPack, format: String) {
    log.info("Received {} records as SenML {}", pack.size(), format)
    store.add(pack)
  }
}

/** Redirects the index page to Swagger UI. */
@Hidden
@Controller
class IndexController {

  @GetMapping("/") //
  fun index() = "redirect:/swagger-ui/index.html"
}
