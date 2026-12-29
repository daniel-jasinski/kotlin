// K2: class 'C' must override 'removeAt' because it inherits multiple implementations for it.
interface K { fun removeAt(x: Int): Int = 1 }
open class C : java.util.LinkedList<Int>(), K
