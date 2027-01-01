// WITH_STDLIB
// MODULE: lib
// FILE: lists.kt
@file:[JvmName("Lists") Suppress("UNUSED_VARIABLE", "UNUSED_PARAMETER", "NOTHING_TO_INLINE")]
@file:[OptIn(Marked::class)]

import kotlin.annotation.AnnotationTarget.*

@RequiresOptIn
annotation class Marked

@Retention(AnnotationRetention.RUNTIME)
annotation class One

@Retention(AnnotationRetention.RUNTIME)
annotation class Two(val text: String = "two", vararg val numbers: Int)

@[Repeatable Retention(AnnotationRetention.RUNTIME)]
annotation class Many(val n: Int)

@[Target(TYPE) Retention(AnnotationRetention.RUNTIME)]
annotation class OnType(val n: Int = 0)

@[Target(EXPRESSION, FUNCTION, LOCAL_VARIABLE) Retention(AnnotationRetention.SOURCE)]
annotation class Anywhere

@[One Two("class", 1, 2)]
@Many(1) @[Many(2)
    Many(3)] open class Holder(
    @[One Two] val plain: String,
    @field:[One Two("field")] @get:[One] @param:[Two("param")] var sited: Int,
    @[JvmField Two] val field: Int,
) {
    @[JvmOverloads One]
    constructor(@[One] text: String = "text") : this(text, 1, 2)

    @field:[One
        Two("body")]
    @get:[JvmName("other") Two("getter")] @set:[One] @setparam:[Two("value")]
    var property: @[OnType(1)] String = "property"

    @[Volatile JvmField] var shared = 0

    @property:[One Two] val nothing get() = 1

    @[Throws(java.io.IOException::class) One] fun thrower() { throw java.io.IOException("thrown") }

    @[Deprecated("old", level = DeprecationLevel.WARNING) kotlin.jvm.JvmName("renamed")] fun old(): @[OnType(2) JvmSuppressWildcards] List<@[OnType] String> = listOf("old")

    companion object {
        @[JvmStatic One] fun static() = "static"
        @[JvmStatic] @get:[One] val value = "value"
        @[JvmField] val constant = "constant"
    }
}

@[JvmInline] value class Wrapped(@[Suppress("unused")] val text: String)

enum class Entry { @[One Two("entry")] FIRST, @[Deprecated("")] SECOND }

@[One Marked] fun marked(@[Two] a: Int, block: @[OnType(3)] (Int) -> Int = @[Anywhere] { it + a }): Int {
    @[Suppress("UNCHECKED_CAST") Anywhere] val local = block(a)
    @[Anywhere Suppress("USELESS_CAST")] (local as Int)
    @[Anywhere] fun inner() = local
    return (@[Anywhere Suppress("x")] inner())
}

@[One Marked] fun String.extended() = @[Suppress("x")] if (isEmpty()) "empty" else this

// MODULE: main(lib)
// FILE: box.kt
@file:[OptIn(Marked::class) Suppress("DEPRECATION")]

fun Array<Annotation>.shown() = map { a ->
    when (a) {
        is One -> "One"
        is Two -> "Two(${a.text}${a.numbers.joinToString("") { ", $it" }})"
        is Many -> "Many(${a.n})"
        else -> if (a.annotationClass.java.name.startsWith("Many")) "container" else a.annotationClass.simpleName
    }
}.sortedBy { it }.joinToString(" ")

fun check(expected: String, actual: String) { if (expected != actual) throw AssertionError("expected $expected but was $actual") }

fun box(): String {
    val c = Holder::class.java
    check("One Two(class, 1, 2)", c.annotations.filter { it is One || it is Two }.toTypedArray().shown())
    check("1 2 3", c.getAnnotationsByType(Many::class.java).joinToString(" ") { it.n.toString() })
    check("One Two(field)", c.getDeclaredField("sited").annotations.shown())
    check("One", c.getMethod("getSited").annotations.shown())
    check("", c.getMethod("setSited", Int::class.java).annotations.shown())
    val parameters = c.getConstructor(String::class.java, Int::class.java, Int::class.java).parameterAnnotations
    check("One Two(two)|Two(param)|Two(two)", parameters.joinToString("|") { it.shown() })
    check("One", c.getConstructor(String::class.java).annotations.shown())
    check("One", c.getConstructor().annotations.shown())
    check("One Two(body)", c.getDeclaredField("property").annotations.shown())
    check("Two(getter)", c.getMethod("other").annotations.shown())
    val setter = c.getMethod("setProperty", String::class.java)
    check("One", setter.annotations.shown())
    check("Two(value)", setter.parameterAnnotations.single().shown())
    check("true", java.lang.reflect.Modifier.isVolatile(c.getField("shared").modifiers).toString())
    check("IOException", c.getMethod("thrower").exceptionTypes.single().simpleName)
    check("Deprecated", c.getMethod("renamed").annotations.shown())
    check("static", c.getMethod("static").invoke(null) as String)
    check("JvmStatic One", c.getMethod("static").annotations.shown())
    check("value", c.getMethod("getValue").invoke(null) as String)
    check("constant", Holder.constant)
    check("One Two(entry)", Entry::class.java.getField("FIRST").annotations.shown())
    check("true", Entry::class.java.getField("SECOND").isAnnotationPresent(Deprecated::class.java).toString())
    check("4", marked(2).toString())
    check("old", Holder("text").old().single())
    val lists = Class.forName("Lists")
    check("One", lists.getMethod("extended", String::class.java).annotations.filter { it is One || it is Two }.toTypedArray().shown())
    check("empty", "".extended())
    check("w", Wrapped("w").text)
    return "OK"
}
