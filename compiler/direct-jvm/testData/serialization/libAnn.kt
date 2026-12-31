// MODULE: lib
// FILE: lib.kt
package l

import kotlinx.serialization.*

@SerialInfo annotation class N(val v: Int, val s: Array<String> = [])
@InheritableSerialInfo annotation class H(val v: String)
annotation class Z

// MODULE: main(lib)
// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import l.*

@Serializable @N(1) @H("h") @Z class U(@N(2, ["a"]) val p: Int, @Z val q: E)
@Serializable @N(5) enum class E { @N(3) X, Y }
@Serializable @H("i") open class B
@Serializable class C : B()
@Serializable @H("i") sealed interface SI { @Serializable @H("i") class A : SI }

fun box(): String = listOf(
    roundTrip(U.serializer(), U(1, E.X)),
    roundTrip(E.serializer(), E.X),
    roundTrip(C.serializer(), C()),
    roundTrip(SI.serializer(), SI.A()),
).joinToString()
