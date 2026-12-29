// K2: return type of 'fun iterator(): MutableIterator<Int?>' is not a subtype of the return type of the overridden member 'fun iterator(): Muta...
class M : AbstractMutableList<Int>() { override val size get() = 1
 override fun get(index: Int) = 1
 override fun add(index: Int, element: Int) {}
 override fun removeAt(index: Int) = 1
 override fun set(index: Int, element: Int) = 1
 override fun iterator(): MutableIterator<Int?> = mutableListOf<Int?>(0).iterator() }
