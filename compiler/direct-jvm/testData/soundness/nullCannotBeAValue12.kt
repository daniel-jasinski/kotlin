// K2: null cannot be a value of a non-null type 'String'.
class M : HashMap<String, Int>()
fun t(m: M) { m.keys.add(null) }
