// K2: null cannot be a value of a non-null type 'String'.
fun t(m: java.util.TreeMap<String, Int>) { m.keys.add(null) }
