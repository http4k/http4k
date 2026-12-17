package org.http4k.contract.jsonschema.v3

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonPropertyDescription
import org.http4k.format.ConfigurableJackson
import org.http4k.format.Jackson
import java.lang.reflect.Method
import kotlin.reflect.KParameter
import kotlin.reflect.full.memberProperties
import kotlin.reflect.jvm.javaField
import kotlin.reflect.jvm.javaGetter

object JacksonJsonPropertyAnnotated : FieldRetrieval {
    override fun invoke(target: Any, name: String) =
        SimpleLookup(
            metadataRetrievalStrategy = JacksonFieldMetadataRetrievalStrategy
        )(target, target.javaClass.findName(name) ?: throw NoFieldFound(name, this))

    private fun Class<Any>.findName(name: String): String? =
        kotlin.constructors.first().parameters.firstNotNullOfOrNull { f ->
            f.annotations.filterIsInstance<JsonProperty>().find { it.value == name }
                ?.let { f.name }
        }
            ?: try {
                superclass?.findName(name)
            } catch (e: IllegalStateException) {
                throw NoFieldFound(name, this, e)
            }
}

class JacksonJsonNamingAnnotated(private val json: ConfigurableJackson = Jackson) : FieldRetrieval {
    override fun invoke(target: Any, name: String): Field {
        val accessor = json.mapper.serializationConfig.introspect(json.mapper.constructType(target.javaClass))
            .findProperties().find { it.name == name }?.accessor?.member ?: throw NoFieldFound(name, target)
        val property = target::class.memberProperties.find {
            // Jackson may resolve an interface getter to its implementing class.
            when (accessor) {
                is Method -> it.javaGetter?.name == accessor.name
                else -> it.javaField == accessor
            }
        } ?: throw NoFieldFound(name, target)

        return SimpleLookup(metadataRetrievalStrategy = JacksonFieldMetadataRetrievalStrategy)(target, property.name)
    }
}

object JacksonFieldMetadataRetrievalStrategy : FieldMetadataRetrievalStrategy {
    override fun invoke(target: Any, fieldName: String): FieldMetadata =
        FieldMetadata(target.javaClass.findPropertyDescription(fieldName)?.let { mapOf("description" to it) }
            .orEmpty())

    /**
     * Scan all constructors until one contains the property named [name] and has an [JsonPropertyDescription]
     * annotation with non-null value.
     *
     * By scanning multiple constructors, this also works in cases with generated constructors and no-arg constructors.
     */
    private fun Class<Any>.findPropertyDescription(name: String): String? =
        kotlin.constructors.asSequence()
            .mapNotNull { constructor ->
                constructor.parameters.find { parameter ->
                    parameter.kind == KParameter.Kind.VALUE && parameter.name == name
                }
            }
            .map { parameter -> parameter.annotations.filterIsInstance<JsonPropertyDescription>().firstOrNull() }
            .firstNotNullOfOrNull { annotation -> annotation?.value } ?: superclass?.findPropertyDescription(name)
}
