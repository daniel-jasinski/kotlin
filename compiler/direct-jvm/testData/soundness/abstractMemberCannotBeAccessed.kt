// K2: abstract member cannot be accessed directly.
class B : java.util.AbstractList<Int>() { override fun get(index: Int) = super.get(index); override val size = 3 }
