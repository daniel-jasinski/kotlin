// FILE: a.kt
package p

import kotlinx.serialization.*

private val top = 7
private fun mk() = top + 1
@Serializable open class X(private val q: Int = mk(), val r: String = "$top") { private val z = mk() * q }

// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import p.*

@Serializable class V(val x: Int = 3) : X()

fun box(): String = listOf(
    roundTrip(V.serializer(), V()),
    roundTrip(X.serializer(), X(8)),
).joinToString()
