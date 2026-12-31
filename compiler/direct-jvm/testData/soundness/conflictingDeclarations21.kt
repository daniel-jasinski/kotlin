// K2: conflicting declarations:
class C { context(a: Int, b: String) val f: Int get() = 1
@get:JvmName("x") context(b: String, a: Int) val f: Int get() = 1 }
