// MODULE: lib
// FILE: lib.kt
package l

import kotlinx.serialization.*

@InheritableSerialInfo annotation class H(val v: String)

// MODULE: main(lib)
// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import l.*

@Serializable @H("i") open class B
@Serializable class C : B()
@Serializable @H("i") sealed interface SI { @Serializable class A : SI }

fun box(): String = listOf(
    roundTrip(C.serializer(), C()),
    roundTrip(SI.serializer(), SI.A()),
    roundTrip(SI.A.serializer(), SI.A()),
).joinToString()
