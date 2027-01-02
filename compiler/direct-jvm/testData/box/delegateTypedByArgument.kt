import kotlin.reflect.KProperty
class Cell<T>(var v: T)
operator fun <T> Cell<T>.getValue(o: Any?, p: KProperty<*>): T = v
operator fun <T> Cell<T>.setValue(o: Any?, p: KProperty<*>, n: T) { v = n }
class Saver<T>
fun <T : Any> saved(saver: Saver<T>, init: () -> T): T = init()
val saver = Saver<Cell<String?>>()
fun <T> cell(v: T) = Cell(v)
private fun result(): String {
    var a by saved(saver = saver) { cell(null) }
    val before = a
    a = "x"
    return "$before $a"
}

fun box(): String = result().let { if (it == "null x") "OK" else it }
