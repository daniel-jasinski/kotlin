// K2: receiver type 'MutableList<CapturedType(out Any)>' contains out projection which prohibits the use of 'fun add(element: E): Boolean'.
class Inv<T>(var item: T) { fun set(t: T) { item = t }; fun same(o: Inv<T>) = o; fun list(): MutableList<T> = mutableListOf(item) }
class Out<out T>(val item: T)
val ps: List<Inv<out Any>> = listOf<Inv<out Any>>(Inv("a"), Inv(1)); val ins: List<Inv<in Int>> = listOf<Inv<in Int>>(Inv<Any>("a"), Inv<Number>(1)); val st: List<Inv<*>> = ps
fun <T> use(x: Inv<T>, f: (Inv<T>) -> Unit) = f(x)
fun <T, R> mapIt(x: List<T>, f: (T) -> R): List<R> = x.map(f)
fun box(): String { val r = buildList { ps.forEach { add(1); it.list().add(get(0)) } }; return "$r" }
