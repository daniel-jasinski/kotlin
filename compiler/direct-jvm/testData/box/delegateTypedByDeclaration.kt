import kotlin.reflect.KProperty
class Cell<out T>(val v: T)
operator fun <T> Cell<T>.getValue(o: Any?, p: KProperty<*>): T = v
fun <T> cell(v: T): Cell<T> = Cell(v)
open class Spec<T>(val name: String)
class Spring<T>(val limit: T?) : Spec<T>("spring $limit")
fun <T> spring(a: Int, limit: T?) = Spring(limit)
fun <T> pick(spec: Spec<T>, limit: T?): String {
    val s: Spec<T> by cell(spec.run { if (limit != null && this is Spring && this.limit != limit) spring(1, limit) else this })
    return s.name
}
class Holder { val x: CharSequence by cell("t"); val y: Any? by cell(1); val z: Number by lazy { 2 } }
private fun result(): String = pick(Spring(1), 2) + pick(Spec<Int>("plain"), 2) + Holder().let { "${it.x}${it.y}${it.z}" }

fun box(): String = result().let { if (it == "spring 2plaint12") "OK" else it }
