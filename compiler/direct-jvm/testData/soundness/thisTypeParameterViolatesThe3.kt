// K2: this type parameter violates the Non-Expansive Inheritance Restriction.
interface M<K : Any, U : M<K, U>> : Comparable<M<Any, *>>
