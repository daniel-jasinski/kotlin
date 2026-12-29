// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
fun f(): Int { val n: Map<String, Int> = hashMapOf(); n.run { put("a", 1) }; return n["a"]!! }
fun box() = if (f() == 1) "OK" else "no"
