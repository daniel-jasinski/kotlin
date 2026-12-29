// K2: initializer type mismatch: expected 'MutableSet<String?>', actual 'MutableSet<String>'.
fun t(m: HashMap<String, Int>) { val s: MutableSet<String?> = m.keys }
