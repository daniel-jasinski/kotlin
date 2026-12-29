// K2: this type does not have a constructor.
class A : Comparable<A>() { override fun compareTo(other: A) = 1 }
