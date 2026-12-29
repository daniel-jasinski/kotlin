// K2: class 'D' is not abstract and does not implement abstract member
interface K { fun remove(i: Int): Boolean }
abstract class C : java.util.LinkedList<Int>(), K
class D : C()
