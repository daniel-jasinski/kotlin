// K2: null cannot be a value of a non-null type 'Int'.
fun b(y: Int, z: Int) {}
fun f() { b(throw Exception(), null) }
