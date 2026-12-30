// K2: unresolved reference 'length' on receiver of type 'Data'.
open class B<T> { open var x: T? = null }
class D : B<String>()
class Data(val x: Int)
fun box(d: D) { (d as B<Data>).x = Data(42); d.x?.length }
