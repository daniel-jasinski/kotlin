// K2: object access cannot have explicit type arguments.
class O<T> { companion object; class N<S> { companion object } }
val a = O.N<String>
