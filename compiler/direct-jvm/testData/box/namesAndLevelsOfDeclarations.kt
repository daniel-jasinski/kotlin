// WITH_STDLIB
// WITH_REFLECT
// JVM_TARGET: 1.8
// FILE: a.kt
interface Same<T : Comparable<T>, U : T> {
    fun <T : U> pick(x: T, u: U): Map<T, U> = mapOf(x to u)
}

class Both : Same<Int, Int>

data class Config(
    @Deprecated("old", level = DeprecationLevel.ERROR) val a: Int = 1,
    @Deprecated("gone", level = DeprecationLevel.HIDDEN) val b: Int = 2,
    val c: Int = 3,
) {
    companion object {
        @JvmStatic @JvmName("copy\$default") fun copied(x: Config, y: Int): Int = x.c + y
    }
}

annotation class Kinds(val x: Int = 7, val names: Array<String> = ["a", "b"], val of: kotlin.reflect.KClass<*> = String::class)

fun box(): String {
    if (Both().pick(1, 2) != mapOf(1 to 2)) return "same names"
    val (x, y, z) = Config(b = 5).copy(c = 9)
    if (x + y + z != 15) return "$x $y $z"
    if (Config.copied(Config(), 4) != 7) return "copy"
    val retention = kotlin.annotation.Retention()
    if (retention.value != AnnotationRetention.RUNTIME) return retention.toString()
    val deprecated = Deprecated("m")
    if (deprecated.level != DeprecationLevel.WARNING || deprecated.replaceWith != ReplaceWith("")) return deprecated.toString()
    val java = java.lang.Deprecated("9")
    if (java.since != "9" || java.forRemoval) return java.toString()
    val k = Kinds(names = arrayOf("q"))
    if (k.x != 7 || k.names.single() != "q" || k.of != String::class) return k.toString()
    return "OK"
}
