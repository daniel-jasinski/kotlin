package library

import java.io.IOException

annotation class Mark(val value: String = "")

@Retention(AnnotationRetention.BINARY)
annotation class Trace(val value: String = "")

typealias Handler = (request: String) -> Int

/** Classes that extend these get bridges from the generic signatures. */
interface Default<T> {
    fun a(x: T & Any): String = "Default"
    fun b(x: T): String = "Default"
}
abstract class FromDefault<T> : Default<T>
abstract class Open<T> {
    open fun a(x: T & Any): String = "Open"
    open fun b(x: T): String = "Open"
    open fun c(x: T?): String = "Open"
}
abstract class Bounded<T : Any> { open fun a(x: T): String = "Bounded" }
abstract class Two<P, R> { open fun a(x: String, p: P): R = TODO() }
abstract class Units : Two<Unit, Unit>() { override fun a(x: String, p: Unit) {} }
abstract class Closed<T> { open fun a(x: T): String = "Closed" }
abstract class HasFinalBridge : Closed<String>() { override fun a(x: String): String = "HasFinalBridge" }

interface Throwing<A, R> { @Throws(IOException::class) fun go(a: A): R }
abstract class AbstractThrowing<T> { @Throws(IOException::class) open fun go(a: T?) {} }
abstract class Between : Throwing<String, Int>

interface Functions {
    fun accept(p: suspend (name: String, Int) -> Unit) {}
    val handler: (request: String) -> Int get() = { 1 }
}
interface Generic {
    fun <T> one(f: () -> T): T = f()
    fun <T, K : T> two(f: () -> T): T = f()
    var <T> List<T>.count: Int
        get() = 1
        set(x) {}
}
