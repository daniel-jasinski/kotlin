// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
class C(x: Map<String, Int>) { private val n: Map<String, Int>; init { n = if (x.isEmpty()) hashMapOf() else x; n.run { put("a", 1) } } }
