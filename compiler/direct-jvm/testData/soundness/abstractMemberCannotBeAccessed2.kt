// K2: abstract member cannot be accessed directly.
class B : java.util.AbstractList<Int>() { override fun get(index: Int) = 1; override val size get() = super.size }
