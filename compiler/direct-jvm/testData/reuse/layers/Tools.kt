package layers

import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty

typealias Check<T> = (T) -> Boolean
typealias Price = Amount

fun interface Rule<T> { fun holds(value: T): Boolean }

@RequiresOptIn
annotation class Unstable

@DslMarker
annotation class Dsl

@Dsl
class Builder {
    private val parts = ArrayList<String>()
    fun part(text: String) { parts += text }
    fun group(name: String, fill: Builder.() -> Unit) { parts += name + Builder().apply(fill).build() }
    fun build(): String = parts.joinToString(",", "(", ")")
}

fun build(fill: Builder.() -> Unit): String = Builder().apply(fill).build()

class Named<T>(private val value: T) : ReadOnlyProperty<Any?, T> {
    override fun getValue(thisRef: Any?, property: KProperty<*>): T = value
}

class Range(val from: Int, val to: Int) {
    operator fun iterator(): Iterator<Int> = (from..to).iterator()
    operator fun contains(x: Int): Boolean = x in from..to
}

@PublishedApi
internal fun log(text: String) { println(text) }

inline fun <T> traced(name: String, action: () -> T): T {
    log(name)
    return try { action() } finally { log("end of $name") }
}

inline fun <reified T> List<*>.only(crossinline rule: (T) -> Boolean): List<T> = object { fun find() = filterIsInstance<T>().filter { rule(it) } }.find()

fun <T> all(vararg rules: Rule<T>): Rule<T> = Rule { value -> rules.all { it.holds(value) } }

@Unstable
fun unstable(): Int = 3
fun describe(value: Any): String = "any $value"
fun describe(value: Amount): String = "${value.cents.count / Amount.SCALE} ${value.currency.sign}"
