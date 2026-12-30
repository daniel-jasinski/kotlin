// FILE: a0.kt
package a0

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
g(x.m1())!!.length
}

// FILE: a2.kt
package a2

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
g(x.m3())!!.length
}

// FILE: a3.kt
package a3

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
g(x.m4())!!.length
}

// FILE: a4.kt
package a4

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
g(x.m5())!!.length
}

// FILE: a5.kt
package a5

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
g("".m6())!!.length
}

// FILE: a6.kt
package a6

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
nn(g(x.m1())).length
}

// FILE: a8.kt
package a8

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
nn(g(x.m3())).length
}

// FILE: a9.kt
package a9

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
nn(g(x.m4())).length
}

// FILE: b0.kt
package b0

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
nn(g(x.m5())).length
}

// FILE: b1.kt
package b1

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
nn(g("".m6())).length
}

// FILE: b2.kt
package b2

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
h(x.m1())!!.length
}

// FILE: b3.kt
package b3

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
h(x.m2())!!.length
}

// FILE: b4.kt
package b4

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
h(x.m3())!!.length
}

// FILE: b5.kt
package b5

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
h(x.m4())!!.length
}

// FILE: b6.kt
package b6

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
h(x.m5())!!.length
}

// FILE: b7.kt
package b7

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
h("".m6())!!.length
}

// FILE: b8.kt
package b8

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r: String? = g(x.m1())
}

// FILE: c0.kt
package c0

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r: String? = g(x.m3())
}

// FILE: c1.kt
package c1

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r: String? = g(x.m4())
}

// FILE: c2.kt
package c2

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r: String? = g(x.m5())
}

// FILE: c3.kt
package c3

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r: String? = g("".m6())
}

// FILE: c4.kt
package c4

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = g(x.m1())
r!!.length
}

// FILE: c6.kt
package c6

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = g(x.m3())
r!!.length
}

// FILE: c7.kt
package c7

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = g(x.m4())
r!!.length
}

// FILE: c8.kt
package c8

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = g(x.m5())
r!!.length
}

// FILE: c9.kt
package c9

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = g("".m6())
r!!.length
}

// FILE: d0.kt
package d0

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
g(x.m1())?.length
}

// FILE: d2.kt
package d2

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
g(x.m3())?.length
}

// FILE: d3.kt
package d3

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
g(x.m4())?.length
}

// FILE: d4.kt
package d4

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
g(x.m5())?.length
}

// FILE: d5.kt
package d5

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
g("".m6())?.length
}

// FILE: d6.kt
package d6

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = x.m1()
g(r)!!.length
}

// FILE: d7.kt
package d7

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = x.m2()
g(r)!!.length
}

// FILE: d8.kt
package d8

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = x.m3()
g(r)!!.length
}

// FILE: d9.kt
package d9

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = x.m4()
g(r)!!.length
}

// FILE: e0.kt
package e0

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = x.m5()
g(r)!!.length
}

// FILE: e1.kt
package e1

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = "".m6()
g(r)!!.length
}

// FILE: e2.kt
package e2

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = x.m1()
h(r)!!.length
}

// FILE: e3.kt
package e3

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = x.m2()
h(r)!!.length
}

// FILE: e4.kt
package e4

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = x.m3()
h(r)!!.length
}

// FILE: e5.kt
package e5

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = x.m4()
h(r)!!.length
}

// FILE: e6.kt
package e6

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = x.m5()
h(r)!!.length
}

// FILE: e7.kt
package e7

interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
val r = "".m6()
h(r)!!.length
}

// FILE: z3.kt
package z3

class A { val foo = 5 }
infix fun A.foo(x: Int) = "f"
operator fun Int.invoke(x: Int) = "p"
fun box() = if (A() foo 1 == "f") "OK" else "no"

// FILE: z4.kt
package z4

class A { val foo = 5; infix fun foo(x: Int) = "f" }
infix operator fun Int.invoke(x: Int) = "p"
fun box() = if (A() foo 1 == "f") "OK" else "no"

// FILE: z5.kt
package z5

class A { val foo: (Int) -> String = { "p" } }
infix fun A.foo(x: Int) = "f"
fun box() = if (A() foo 1 == "f") "OK" else "no"

// FILE: box.kt
fun box(): String {
    z3.box().let { if (it != "OK") return "z3: $it" }
    z4.box().let { if (it != "OK") return "z4: $it" }
    z5.box().let { if (it != "OK") return "z5: $it" }
    return "OK"
}
