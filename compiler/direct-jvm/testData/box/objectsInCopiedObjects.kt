// WITH_STDLIB
// MODULE: lib
// FILE: lib.kt
package lib

interface Named { val name: String }

inline fun <reified T> nested() = object {
    fun make() = object : Named { override val name: String = T::class.java.simpleName }
    fun all() = arrayOf(make(), make())
}.let { it.all().size.toString() + it.make().name }

// MODULE: main(lib)
// FILE: main.kt
import lib.*

fun box(): String = if (nested<String>() + nested<Int>() == "2String2Integer") "OK" else nested<String>() + nested<Int>()
