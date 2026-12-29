// K2: abstract member cannot be accessed directly.
class C : java.util.AbstractSet<Int>() { override fun iterator() = mutableListOf(1).iterator(); override val size get() = super.size }
