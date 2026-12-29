// K2: class 'C' is not abstract and does not implement abstract member
interface K { fun remove(i: Int): Boolean }
open class C : java.util.LinkedList<String>(), K
