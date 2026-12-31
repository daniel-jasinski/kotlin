// FILE: a.kt
package p

import kotlinx.serialization.*

@Serializable sealed class S { abstract val q: Int }
@Serializable sealed interface I

// FILE: b.kt
package p

import kotlinx.serialization.*

@Serializable class A(override val q: Int) : S(), I
@Serializable @SerialName("bb") class B(override val q: Int, val i: I?) : S()
@Serializable enum class E : I { X }

// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

import p.*

fun box(): String = listOf(
    roundTrip(S.serializer(), A(1)),
    roundTrip(S.serializer(), B(1, E.X)),
    roundTrip(I.serializer(), A(1)),
).joinToString()
