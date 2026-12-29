// Lambdas and functions for functional interfaces that are classes, as the options of the module ask for.
// WITH_REFLECT
// LAMBDAS: CLASS
// SAM_CONVERSIONS: CLASS
// ASSERTIONS_MODE: jvm

class Keeper(val base: Int) {
    val adds = { x: Int -> x + base }
    fun nested(): () -> () -> Any = { { object { override fun toString() = "in" } } }
    fun <T : Any> same(t: T): () -> T = { t }
}

inline fun twice(crossinline f: () -> Int): () -> Int = { f() + f() }

val global: (String) -> Int = { it.length }
val extension = fun String.(n: Int): String = this + n

fun named() = "ran"

fun box(): String {
    val keeper = Keeper(2)
    if (keeper.adds(3) != 5) return "call"
    if (keeper.adds.toString() != "(kotlin.Int) -> kotlin.Int") return "text ${keeper.adds}"
    if (global.javaClass.superclass.name != "kotlin.jvm.internal.Lambda") return "superclass"
    if (global.javaClass.name != "LambdaClassesKt\$global$1") return "name ${global.javaClass.name}"
    if (global.javaClass.enclosingMethod != null || keeper.adds.javaClass.enclosingClass != Keeper::class.java) return "enclosing"
    val local = keeper.nested()()
    if (local().toString() != "in" || local().javaClass.enclosingMethod?.name != "invoke") return "nested"
    if (keeper.same("a")() != "a" || "s".extension(1) != "s1") return "captured"
    var n = 0
    if (twice { ++n }() != 3) return "inline"

    val f = { n = 10 }
    val made = Runnable(f)
    made.run()
    if (n != 10 || made.javaClass.name != "LambdaClassesKt\$sam\$java_lang_Runnable$0") return "wrapper ${made.javaClass.name}"
    val call = java.util.concurrent.Callable(::named)
    if (call.call() != "ran") return "reference"
    if (Runnable { n++ }.javaClass.isHidden) return "hidden"

    // The JVM runs tests with assertions or without. The message is only for a check that fails.
    val checks = Keeper::class.java.desiredAssertionStatus()
    val thrown = try { assert(n < 0) { n = -5; "low" }; null } catch (e: AssertionError) { e.message }
    if (thrown != (if (checks) "low" else null) || (n == -5) != checks) return "assert $thrown $n"
    return "OK"
}
