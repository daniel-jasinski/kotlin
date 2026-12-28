/** A deliberate refusal to generate code. Implementation faults must escape
 * the differential harness, even when they are IllegalStateExceptions. */
class UnsupportedKotlin(message: String) : IllegalArgumentException(message)

internal fun decline(message: String): Nothing = throw UnsupportedKotlin(message)

internal inline fun admit(condition: Boolean, reason: () -> String = { "Unsupported Kotlin construct" }) {
    if (!condition) decline(reason())
}

internal inline fun <T : Any> admitNotNull(value: T?, reason: () -> String = { "Missing required declaration" }): T =
    value ?: decline(reason())
