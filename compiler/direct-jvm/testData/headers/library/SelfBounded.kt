package library

abstract class Node<T : Node<T>> { abstract val self: T; inner class Part<P : Part<P>> }
interface Ranked<A : Ranked<A, B>, B : Comparable<B>> { fun rank(other: A): B }
