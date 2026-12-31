package support

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json

private val formats = listOf(
    Json,
    Json { encodeDefaults = true; allowStructuredMapKeys = true; allowSpecialFloatingPointValues = true },
)

/** Everything that a serializer says about its type and does with a value. */
fun <T> roundTrip(serializer: KSerializer<T>, value: T): String = formats.joinToString(prefix = show(serializer.descriptor, 0)) { json ->
    attempt {
        val text = json.encodeToString(serializer, value)
        val again = json.encodeToString(serializer, json.decodeFromString(serializer, text))
        text + again + attempt { json.encodeToString(serializer, json.decodeFromString(serializer, "{}")) }
    }
}

private fun attempt(action: () -> String): String = try { action() } catch (e: Exception) { e.toString() }

private fun show(type: SerialDescriptor, depth: Int): String {
    val elements = if (depth > 2) emptyList() else type.elementNames.mapIndexed { i, name ->
        name + type.isElementOptional(i) + type.getElementAnnotations(i) + show(type.getElementDescriptor(i), depth + 1)
    }
    return "${type.serialName} ${type.kind} ${type.annotations} ${type.isNullable} ${type.isInline} $elements"
}
