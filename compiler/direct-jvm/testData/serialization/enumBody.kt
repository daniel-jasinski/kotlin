import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable enum class E(val q: Int) { A(1) { override fun f() = 1 }, @SerialName("bb") B(2) { override fun f() = 2 }; abstract fun f(): Int }

fun box(): String = listOf(
    roundTrip(E.serializer(), E.A),
    roundTrip(E.serializer(), E.B),
    roundTrip(ListSerializer(E.serializer()), E.entries.toList()),
).joinToString()
