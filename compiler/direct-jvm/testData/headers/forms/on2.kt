package forms.on2
fun f() = Metadata()
fun g() = Metadata(kind = 2)
fun main() { println(f()); println(g().kind) }
