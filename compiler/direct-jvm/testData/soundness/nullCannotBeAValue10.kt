// K2: null cannot be a value of a non-null type 'Int'.
fun t(m: HashMap<String, Int>) { m.values.add(null) }
