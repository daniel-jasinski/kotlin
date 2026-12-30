// FILE: a3.kt
package a3

class B<T> { fun yi(t: T) {}; fun get(): T = TODO() }
fun <T> build(f: B<T>.() -> Unit): B<T> = B<T>().also { it.f() }
fun g(y: Long) {}
fun t() { build { yi(1); g(get()) } }

// FILE: b2.kt
package b2

fun <T> gl(r: T, b: (T) -> Unit) {}
fun foo(x: Any) {}
fun t() { gl({}, ::foo) }

// FILE: b3.kt
package b3

fun <T> gl(r: T, b: (T) -> Unit) {}
fun foo(x: () -> Unit) {}
fun t() { gl({}, ::foo) }

// FILE: b6.kt
package b6

fun <T> gl(b: (T) -> Unit, r: T) {}
fun foo(x: () -> Unit) {}
fun t() { gl(::foo, {}) }

// FILE: b7.kt
package b7

fun <T> gl(r: T, b: (T) -> Unit) {}
fun t() { gl({}, { x -> x() }) }

// FILE: b8.kt
package b8

fun <T> gl(r: T, b: T) {}
fun foo(x: Any) {}
fun t() { gl({}, ::foo) }

// FILE: ba.kt
package ba

fun <T> gl(r: T, b: (T) -> Unit) {}
fun foo(x: Any) {}
fun t() { gl(fun() {}, ::foo) }

// FILE: bb.kt
package bb

fun <T> gl(r: T, b: (T) -> Unit) {}
fun foo(vararg x: String) {}
fun t() { gl("", ::foo) }

// FILE: bc.kt
package bc

fun <T> gl(r: T, b: (T) -> Unit) {}
fun h(x: Int) {}
fun foo(x: Any) {}
fun t() { gl(::h, ::foo) }

// FILE: c3.kt
package c3

fun <R1> build(block: TI<R1>.() -> Unit): R1 = TODO()
interface TI<R> { fun emit(r: R); fun get(): R }
fun g(y: Long) {}
fun test() { val r = build l2@{ emit(1); g(get()) } }

// FILE: c6.kt
package c6

fun <R1> build(block: TI<R1>.() -> Unit): R1 = TODO()
interface TI<R> { fun emit(r: R); fun get(): R }
fun g(y: Long) {}
fun test() { val r = build l1@{ emit("1"); build l2@{ emit(1); val z: Long = get() }; "" } }

// FILE: d2.kt
package d2

fun <R1> build(block: TI<R1>.() -> Unit): R1 = TODO()
interface TI<R> { fun emit(r: R); fun get(): R }
fun h(f: () -> Unit) {}
fun test() { h { build<Int> { emit(1) } } }

// FILE: d4.kt
package d4

fun <R1> build(block: TI<R1>.() -> Unit): R1 = TODO()
interface TI<R> { fun emit(r: R); fun get(): R }
fun h(f: () -> Unit) {}
fun test() { h { build { emit(1) }.toString() } }

// FILE: d5.kt
package d5

fun <R1> build(block: TI<R1>.() -> Unit): R1 = TODO()
interface TI<R> { fun emit(r: R); fun get(): R }
fun test() { build { emit(1) } }
fun box() = "OK"

// FILE: d8.kt
package d8

fun <R1> build(block: TI<R1>.() -> Unit): List<R1> = TODO()
interface TI<R> { fun emit(r: R); fun get(): R }
fun h(f: () -> Unit) {}
fun test(b: Boolean) { h { build { emit(1) } } }
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    d5.box().let { if (it != "OK") return "d5: $it" }
    d8.box().let { if (it != "OK") return "d8: $it" }
    return "OK"
}
