package org.http4k.contract.openapi.v3

import com.fasterxml.jackson.annotation.JsonProperty
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.contract.contract
import org.http4k.contract.meta
import org.http4k.contract.openapi.ApiInfo
import org.http4k.contract.openapi.OpenAPIJackson
import org.http4k.core.Method
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.junit.jupiter.api.Test

class JacksonAnnotatedFieldsOpenApiTest {

    data class Obj(@JsonProperty("Name") val name: String)

    val app = contract {
        renderer = OpenApi3(ApiInfo("", ""))
        routes += "/echo" meta {
            receiving(OpenAPIJackson.autoBody<Obj>().toLens() to Obj("jim"))
        } bindContract Method.POST to { _: Request -> Response(Status.OK) }
    }

    @Test
    fun `does not blow up when rendering open api`() {
        app(Request(GET, "/"))
    }

    data class AcronymFields(val rKg: Int, val pKg: Int, val gKg: Int)

    @Test
    fun `renders OpenAPI for Jackson mangled getter names`() {
        val body = OpenAPIJackson.autoBody<AcronymFields>().toLens()
        val app = contract {
            renderer = OpenApi3(ApiInfo("", ""))
            routes += "/mass" meta {
                returning(Status.OK, body to AcronymFields(1, 2, 3))
            } bindContract GET to { _: Request -> Response(Status.OK) }
        }

        val description = OpenAPIJackson.parse(app(Request(GET, "/")).bodyString())
        val properties = description.path("components").path("schemas").path("AcronymFields").path("properties")

        assertThat(properties.fieldNames().asSequence().toSet(), equalTo(setOf("rkg", "pkg", "gkg")))
        assertThat(properties.path("rkg").path("type").asText(), equalTo("integer"))
        assertThat(properties.path("rkg").path("example").asInt(), equalTo(1))
    }
}
