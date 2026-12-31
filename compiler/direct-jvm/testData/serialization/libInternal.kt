// MODULE: lib
// FILE: lib.kt
package l

import kotlinx.serialization.*

@Serializable open class X internal constructor(internal val a: Int, @PublishedApi internal val b: Int = 3) { companion object { fun mk() = X(1) } }

// MODULE: main(lib)
// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import l.*

@Serializable class U(val p: X)

fun box(): String = listOf(
    roundTrip(U.serializer(), U(X.mk())),
).joinToString()
