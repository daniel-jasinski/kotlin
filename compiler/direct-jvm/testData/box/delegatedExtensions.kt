// WITH_STDLIB
import kotlin.reflect.KProperty

class Held<in T, R>(var held: R) {
    operator fun getValue(owner: T, p: KProperty<*>): R = held
    operator fun setValue(owner: T, p: KProperty<*>, v: R) { held = v }
}
class Echo<T> { operator fun getValue(owner: T, p: KProperty<*>): Pair<T, String> = owner to p.name }
class Provider { operator fun provideDelegate(owner: Any?, p: KProperty<*>) = lazy { "$owner ${p.name}" } }

var String.mark: String? by Held(null)
var Int.mark by Held("int")
val String.length2 by String::length
val String.echo: Pair<String, String> by Echo()
val String.provided by Provider()

class Home {
    var String.inside by Held(1)
    val own: Pair<Home, String> by Echo()
    val Int.provided by Provider()
    fun change(): Int { "".inside += 2; return "other".inside }
    fun provided() = 1.provided
    override fun toString() = "home"
}

fun box(): String {
    "a".mark = "b"
    check("c".mark == "b" && 1.mark == "int" && "abc".length2 == 3)
    check("e".echo == ("e" to "echo") && "x".provided == "null provided")
    val home = Home()
    check(home.change() == 3 && home.own == (home to "own") && home.provided() == "home provided")
    return "OK"
}
