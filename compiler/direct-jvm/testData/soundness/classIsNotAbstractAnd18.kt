// K2: class 'C' is not abstract and does not implement abstract member
interface K { fun size(): Int }
open class C : java.util.LinkedList<Int>(), K
