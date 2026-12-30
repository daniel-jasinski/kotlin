// K2: unresolved reference 'length' on receiver of type 'Nothing'.
fun <E : CharSequence> g(f: List<E>): E = TODO()
fun f() { g(listOf<Nothing>()).length }
