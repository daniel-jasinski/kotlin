// FILE: a1.kt
package a1

fun <T> tm(e: Set<Map.Entry<String, Map<String, T>>>): MutableMap<String, MutableMap<String, T>> = e.associateTo(HashMap(e.size)) { it.key to HashMap(it.value) }

// FILE: a2.kt
package a2

fun <T> tm(e: Set<Map.Entry<String, Map<String, T>>>): MutableMap<String, MutableMap<String, T>> = e.associateTo(HashMap(5)) { it.key to HashMap(it.value) }

// FILE: a3.kt
package a3

class Mm<T>(val m: MutableMap<String, MutableMap<String, T>>)
fun <T> tm(e: Set<Map.Entry<String, Map<String, T>>>): Mm<T> = Mm(e.associateTo(HashMap()) { it.key to HashMap(it.value) })

// FILE: a4.kt
package a4

fun tm(e: List<String>): MutableMap<String, Any> = e.associateTo(HashMap()) { it to it.length }

// FILE: a5.kt
package a5

fun g(m: MutableMap<String, Any>) {}
fun tm(e: List<String>) { g(e.associateTo(HashMap()) { it to it.length }) }

// FILE: a6.kt
package a6

fun g(m: MutableList<Any>) {}
fun tm(e: List<String>) { g(e.mapTo(ArrayList()) { it.length }) }

// FILE: b1.kt
package b1

interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> T.res(f: (T) -> Boolean = OD<*>::fo): T? = if (!f(this)) this else null

// FILE: b2.kt
package b2

interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> T.res(): T? = this
fun g(o: OD<*>) = o.res()

// FILE: b3.kt
package b3

interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> T.res(): T? = this
fun g(o: OD<*>) { var ir = o; ir.res()?.let { ir = it } }

// FILE: b4.kt
package b4

interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> T.res(f: (T) -> Boolean): T? = this
fun g(o: OD<*>) = o.res { it === o || it.fo }

// FILE: b5.kt
package b5

interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> T.res(f: (T) -> Boolean): T? = this
fun g(o: OD<*>) = o.res { it.fo }

// FILE: b6.kt
package b6

interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> T.res(f: (T) -> Boolean): T? = this
fun <X : Sy> g(o: OD<X>) = o.res { it.fo }

// FILE: b7.kt
package b7

interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> T.res(f: (T) -> Boolean): T? = this
fun <X : Sy> g(o: OD<X>) = o.res { it === o }

// FILE: box.kt
fun box(): String {
    return "OK"
}
