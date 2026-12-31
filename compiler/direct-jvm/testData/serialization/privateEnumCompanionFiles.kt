// FILE: a.kt
package p

import kotlinx.serialization.*

@Serializable enum class E { @SerialName("r") R; private companion object }

// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import p.*

@Serializable class V(val x: E)

fun box(): String = listOf(
    roundTrip(V.serializer(), V(E.R)),
).joinToString()
