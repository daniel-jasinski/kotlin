package sample.contracts

interface Box<T> {
    val value: T
}
class IntBox(override val value: Int) : Box<Int>
class TextBox(override val value: String) : Box<String>
interface MaybeText { val label: String? }
class Eager(override val label: String) : MaybeText
fun boxed(box: Box<Int>): Int = box.value
fun unboxed(box: IntBox): Int = box.value
fun text(box: Box<String>): String = box.value
