// MODULE: lib
// FILE: lib.kt
package l

import kotlinx.serialization.*

enum class E { @SerialName("one") ONE, TWO }

// MODULE: main(lib)
// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import l.*

@Serializable class U(val p: E)

fun box(): String = listOf(
    roundTrip(U.serializer(), U(E.ONE)),
).joinToString()
