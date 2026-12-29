// K2: null cannot be a value of a non-null type 'Int'.
fun f(m: HashMap<String, Int?>) { m.merge("a", null) { a, b -> a } }
