package org.http4k.contract.openapi.v3

import com.fasterxml.jackson.annotation.JsonPropertyDescription
import com.fasterxml.jackson.databind.MapperFeature.USE_STD_BEAN_NAMING
import com.fasterxml.jackson.databind.PropertyNamingStrategies.SNAKE_CASE
import com.fasterxml.jackson.databind.PropertyNamingStrategies.UpperCamelCaseStrategy
import com.fasterxml.jackson.databind.annotation.JsonNaming
import com.fasterxml.jackson.module.kotlin.KotlinModule
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import org.http4k.contract.jsonschema.v3.Field
import org.http4k.contract.jsonschema.v3.FieldMetadata
import org.http4k.contract.jsonschema.v3.JacksonJsonNamingAnnotated
import org.http4k.contract.jsonschema.v3.NoFieldFound
import org.http4k.format.ConfigurableJackson
import org.http4k.format.Jackson
import org.http4k.format.asConfigurable
import org.http4k.format.withStandardMappings
import org.junit.jupiter.api.Test

internal class JacksonJsonNamingAnnotatedTest {

    @JsonNaming(UpperCamelCaseStrategy::class)
    data class Renamed(
        val renamedValue: String = "bob",
        val nullable: String? = "nullable",
        val user_name: String = "name"
    )

    data class Snake(val renamedValue: String = "bob")

    interface NamedFields {
        val renamedValue: String get() = "bob"
    }

    @JsonNaming(UpperCamelCaseStrategy::class)
    class InheritedFields : NamedFields

    @Test
    fun `finds renamed fields inherited from interfaces`() {
        assertThat(standard(InheritedFields(), "RenamedValue"), equalTo(Field("bob", false, FieldMetadata.empty)))
    }

    private val standard = JacksonJsonNamingAnnotated()

    data class AcronymFields(
        val rKg: Int = 1,
        @JsonPropertyDescription("mass") val pKg: Int? = 2
    )

    @Test
    fun `finds Kotlin fields using Jackson legacy getter names`() {
        assertThat(standard(AcronymFields(), "rkg"), equalTo(Field(1, false, FieldMetadata.empty)))
        assertThat(standard(AcronymFields(), "pkg"), equalTo(Field(2, true, FieldMetadata("description" to "mass"))))
    }

    @Suppress("DEPRECATION")
    @Test
    fun `finds Kotlin fields using standard bean getter names`() {
        val json = ConfigurableJackson(Jackson.mapper.copy().configure(USE_STD_BEAN_NAMING, true))
        val retrieval = JacksonJsonNamingAnnotated(json)

        assertThat(retrieval(AcronymFields(), "RKg"), equalTo(Field(1, false, FieldMetadata.empty)))
        assertThat(retrieval(AcronymFields(), "PKg"), equalTo(Field(2, true, FieldMetadata("description" to "mass"))))
    }

    @Test
    fun `applies custom naming strategy to Jackson getter names`() {
        assertThat(
            JacksonJsonNamingAnnotated(CustomJackson)(AcronymFields(), "rkg"),
            equalTo(Field(1, false, FieldMetadata.empty))
        )
    }

    class FieldOnly(@JvmField val rKg: Int = 1)

    @Test
    fun `finds Kotlin JVM fields without getters`() {
        assertThat(standard(FieldOnly(), "rKg"), equalTo(Field(1, true, FieldMetadata.empty)))
    }

    @Test
    fun `finds value from object`() {
        assertThat(
            "nonNullable",
            standard(Renamed(), "RenamedValue"),
            equalTo(Field("bob", false, FieldMetadata.empty))
        )
        assertThat(
            "nonNullableNoRename",
            standard(Snake(), "renamedValue"),
            equalTo(Field("bob", false, FieldMetadata.empty))
        )
        assertThat("nullable", standard(Renamed(), "Nullable"), equalTo(Field("nullable", true, FieldMetadata.empty)))
    }

    @Test
    fun `throws on no field found`() {
        assertThat(
            "non existent",
            { JacksonJsonNamingAnnotated(Jackson)(Renamed(), "non existent") },
            throws<NoFieldFound>()
        )
    }

    object CustomJackson : ConfigurableJackson(
        KotlinModule.Builder().build()
            .asConfigurable()
            .withStandardMappings()
            .done().setPropertyNamingStrategy(SNAKE_CASE)
    )

    @Test
    fun `use custom Jackson naming strategy`() {
        assertThat(
            JacksonJsonNamingAnnotated(CustomJackson)(Snake(), "renamed_value"),
            equalTo(Field("bob", false, FieldMetadata.empty))
        )
    }
}
