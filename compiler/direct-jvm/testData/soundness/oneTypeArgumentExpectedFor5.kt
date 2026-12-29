// K2: one type argument expected for 'class Foo<T> : Any'.
class Foo<T>(val z: T) { class N(val s: String); inner class M; fun k() = 1; val p = 2; companion object { fun c() = 1; val q = 1 } }
val x = Foo::c
