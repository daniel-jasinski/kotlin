// K2: typealias to a compiler-required annotation 'kotlin.jvm.JvmInline' is not allowed. Remove the typealias and use the annotation directly.
typealias J = JvmInline
@J value class V(val x: Int)
