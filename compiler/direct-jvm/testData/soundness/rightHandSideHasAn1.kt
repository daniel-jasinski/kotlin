// K2: right-hand side has an anonymous type. Specify the type explicitly.
interface I<T>
open class S { class C }
fun f() = object : S(), I<C> { }
