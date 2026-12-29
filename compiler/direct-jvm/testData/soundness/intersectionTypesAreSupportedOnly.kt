// K2: intersection types are supported only for definitely non-nullable types: left part must be a type parameter with nullable bounds.
class S<T>(val d: T? & Any)
