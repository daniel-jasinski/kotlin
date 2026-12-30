import old.Old

annotation class Note(val text: String)
annotation class OnProperty(@property:Note("p") @get:Note("g") val x: Int)

interface Bodies<T> {
    fun same(value: T): T = value
    fun defaults(x: Int = 1, y: String = "a") = "$x$y"
    @Note("property") val label: String get() = "bodies" + hidden()
    var stored: T
        get() = error("nothing")
        set(value) { println(value) }
    fun open(): String
    private fun hidden() = 1
}
interface Narrower : Bodies<String> { override fun same(value: String) = super.same(value) + "!" }
class Plain : Bodies<String> { override fun open() = same("plain") + label }
class Deeper : Narrower { override fun open() = same("deeper") + super.defaults(2, "b") }
open class Boxed : Bodies<Int> { override fun open() = "${same(3)}" }
class BoxedMore : Boxed() { override fun open() = super.open() + super.same(4) + same(5) }
class Delegated(other: Bodies<Long>) : Bodies<Long> by other
@JvmInline value class Value(val x: Int) : Bodies<Int> { override fun open() = "${same(x)}" }
enum class Entries : Bodies<Entries> {
    ONE, TWO;
    override fun open() = same(this).name + super.label
}

interface Source<T> { fun next(value: T): T }
interface Text : Source<String> { override fun next(value: String) = "$value, text" }
open class Kept<T> : Source<T> { override fun next(value: T) = value }
class Both : Kept<String>(), Text { override fun next(value: String) = super<Text>.next(value) + super<Kept>.next(value) }
class Inherits : Text

interface Removes<T> : Iterator<T> {
    override fun hasNext() = false
    override fun next(): T = error("nothing")
    fun remove() = println("removed")
}
class Removing : Removes<String>

class OfOld : Old<String> { override fun open() = same("of old") + name }
interface OverOld : Old<Int> { fun more() = same(1) }
class OfOver : OverOld { override fun open() = "${more()}" + name }

@JvmDefaultWithCompatibility
interface Compatible {
    fun body() = 1
    @Note("compatible") val noted: Int get() = 2
}
interface OfCompatible : Compatible { fun more() = body() }
class InheritsCompatible : OfCompatible

fun interface Single { fun run(): Int; fun twice() = run() + run() }

fun main() {
    val single = Single { 21 }
    val nameless = object : Bodies<String> { override fun open() = same("object") }
    val all = listOf(
        Plain().open(), Deeper().open(), BoxedMore().open(), Delegated(object : Bodies<Long> { override fun open() = "long" }).open(), Value(6).open(),
        Entries.ONE.open(), Entries.TWO.open(), (Both() as Kept<String>).next("both"), (Inherits() as Source<String>).next("one"),
        OfOld().open(), OfOver().open(), (OfOld() as Old<String>).same("x"), InheritsCompatible().more(), single.twice(), nameless.open(),
    )
    println(all)
    Removing().remove()
}
