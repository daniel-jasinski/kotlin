// K2: typealias to a compiler-required annotation 'kotlin.Deprecated' is not allowed. Remove the typealias and use the annotation directly.
typealias J = Deprecated
@J("x", level = DeprecationLevel.ERROR) fun f() {}
fun t() = f()
