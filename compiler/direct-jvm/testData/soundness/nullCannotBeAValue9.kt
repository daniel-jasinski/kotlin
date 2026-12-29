// K2: null cannot be a value of a non-null type 'String'.
fun t(m: HashMap<String, Int>) { m.keys.add(null) }
