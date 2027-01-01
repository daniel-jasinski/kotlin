@[DslMarker] annotation class D
@[D] class X { fun a() {} }
@[D] class Y { fun b() {} }
fun x(f: X.() -> Unit) {}
fun y(f: Y.() -> Unit) {}
val z = x { y { a() } }
