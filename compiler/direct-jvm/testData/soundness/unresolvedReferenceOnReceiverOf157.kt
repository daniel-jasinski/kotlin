// K2: unresolved reference 'length' on receiver of type 'Nothing'.
fun <E : CharSequence> g(f: () -> E): E = f()
fun f() { g { throw Exception() }.length }
