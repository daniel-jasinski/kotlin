// FILE: a.kt
package p

import kotlinx.serialization.*

@Serializable class X(val q: Int) { private companion object }
@Serializable enum class E { @SerialName("r") R; private companion object }

// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import p.*

@Serializable class V(val x: X, val l: List<X?>)

fun box(): String = listOf(
    roundTrip(V.serializer(), V(X(1), listOf(X(2), null))),
).joinToString()
