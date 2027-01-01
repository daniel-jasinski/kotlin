// MODULE: lib
// FILE: j/Checks.java
package j;

public interface Checks {
    interface Target {}
    default <T extends Target> String that(T t) { return "target"; }
    default <T extends Comparable<? super T>> String that(T t) { return "comparable"; }
    default <T> String that(T t) { return "any"; }
    default <T extends Exception> String that(T t) { return "exception"; }
}

// MODULE: main(lib)
// FILE: main.kt
import j.Checks

class Goal : Checks.Target
class Plain

class Test : Checks {
    fun all() = that(Goal()) + that("x") + that(Plain()) + that(IllegalStateException())
}

abstract class Middle : Checks
class Low : Middle()

fun box(): String {
    val want = "targetcomparableanyexception"
    val l = Low()
    val low = l.that(Goal()) + l.that("x") + l.that(Plain()) + l.that(IllegalStateException())
    return if (Test().all() == want && low == want) "OK" else Test().all() + " " + low
}
