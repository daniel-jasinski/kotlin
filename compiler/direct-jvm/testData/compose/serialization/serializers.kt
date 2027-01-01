import kotlinx.serialization.*
import kotlinx.serialization.json.Json

@Serializable class Plain(val x: Int)
@Serializable class Changing(var x: Int = 1)
@Serializable class Generic<T>(val x: T)
@Serializable class Two<A, B>(val a: A, var b: B)
@Serializable sealed class Shape { @Serializable class Circle(val r: Int) : Shape(); @Serializable object None : Shape() }
@Serializable enum class Color { RED, GREEN }
@Serializable @JvmInline value class Name(val s: String)
@Serializable class Holder(val plain: Plain, val generic: Generic<Int>, val name: Name, val color: Color)
@Serializable class WithCompanion(val x: List<Int>) { companion object { val y = 1 } }

fun box(): String = Json.encodeToString(Holder(Plain(1), Generic(2), Name("n"), Color.GREEN)) + Json.encodeToString(Two("a", 1)) + Json.encodeToString<Shape>(Shape.Circle(3)) +
    Json.decodeFromString<Changing>("{}").x + Json.encodeToString(WithCompanion(listOf(1)))
