// WITH_STDLIB
class Names : java.util.AbstractList<String>() { override val size get() = 2; override fun get(index: Int) = "n$index" }
class Numbers : java.util.AbstractList<Int>() {
    private val all = arrayListOf(1, 2, 3)
    override val size get() = all.size
    override fun get(index: Int) = all[index]
    override fun set(index: Int, element: Int) = all.set(index, element)
    override fun removeAt(index: Int): Int = all.removeAt(index)
}
class Ages : java.util.AbstractMap<String, Int>() { override val entries: MutableSet<MutableMap.MutableEntry<String, Int>> get() = hashMapOf("a" to 1).entries }
abstract class Base<T> : java.util.AbstractList<T>()
class Same : Base<String>() { override fun get(index: Int) = "s"; override val size get() = 3 }

fun box(): String {
    val names = Names()
    check("n1" in names && names.indexOf("n0") == 0 && names.toString() == "[n0, n1]")
    try { names.removeAt(0); return "removed" } catch (e: UnsupportedOperationException) {}
    val numbers = Numbers()
    check(numbers.removeAt(0) == 1 && numbers.remove(3) && numbers == listOf(2))
    val ages = Ages()
    check(ages["a"] == 1 && ages.size == 1 && ages.keys == setOf("a") && "b" !in ages)
    check(Same().joinToString("") == "sss")
    return "OK"
}
