// LANGUAGE: +ContextParameters
interface K
interface R : K
class C
class D

context(c: C) fun K.t(): String = "K"
context(c: C) fun R.t(): String = "R"
context(c: C) fun K.u(): String = "context K"
fun R.u(): String = "R"
context(c: C) fun R.v(): String = "context R"
fun R.v(x: Int = 1): String = "R default"
context(c: C) fun w(): String = "C"
context(d: D) fun w(): Int = 1

context(c: C)
fun all(r: R): String = "${r.t()},${r.u()},${r.v()},${w()}"

fun box(): String {
    val result = with(C()) { all(object : R {}) }
    return if (result == "R,R,context R,C") "OK" else result
}
