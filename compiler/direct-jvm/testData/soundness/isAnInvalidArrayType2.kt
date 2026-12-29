// K2: 'Array<Nothing>' is an invalid array type.
typealias A<T> = Array<T>
class C : Comparable<A<Nothing>> { override fun compareTo(other: A<Nothing>) = 0 }
