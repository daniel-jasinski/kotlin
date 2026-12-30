package user.added

@Target(AnnotationTarget.VALUE_PARAMETER, AnnotationTarget.CONSTRUCTOR, AnnotationTarget.PROPERTY, AnnotationTarget.FIELD, AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
annotation class Tag(val name: String)

@Repeatable
annotation class Many(val n: Int)

@JvmInline
value class Id(val text: String)

class Hidden(val name: String, val count: Int) {
    @Deprecated("use the other", level = DeprecationLevel.HIDDEN)
    constructor(name: String) : this(name, 1)
}

class Marked @Tag("constructor") constructor(@Tag("id") val id: Id, @param:Tag("count") val count: Int = 1)

open class Several @Tag("first") constructor(val id: Id) {
    @Tag("second") protected constructor(@Tag("text") text: String, size: Int) : this(Id(text + size))
}

@Many(1)
@Many(2)
class Repeated {
    @Many(3) @Many(4) fun twice() = 1
    @Many(5) fun once() = 2
}

interface Constants {
    companion object {
        @JvmField val first = "first"
        @JvmField val second: List<String?> = listOf(null)
    }
}

class Unseen {
    @JvmSynthetic fun hidden() = 1
    @get:JvmSynthetic val value = 2
    @JvmSynthetic @JvmField val field = 3
}

fun interface Step {
    suspend fun run(x: Int): String
}

class Delegated(step: Step, names: List<String>) : Step by step, List<String> by names

data class Pairing(val left: Int, @property:Tag("right") val right: Id?)

inline fun <reified T> filtering(): (Any?) -> Boolean = { it is T }
inline fun <reified T> casting(x: Any?): T? = x as? T

fun either(z: Boolean, a: Map<String, Int>) = if (z) a.keys else a.values

abstract class Guarded<X> {
    protected abstract fun read(i: Int): X?
    protected abstract var held: X
    protected open val any: Any get() = 1
}
open class Opened : Guarded<BooleanArray>() {
    override fun read(i: Int): BooleanArray? = null
    override var held: BooleanArray = booleanArrayOf()
    final override val any: String get() = "any"
}

interface InParts { operator fun component1(): String; operator fun component2(): Int = 2 }
data class Parts(val name: String, val count: Int) : InParts

annotation class Older(@Deprecated("no more") val first: Int = 1, val second: Int = 2)
