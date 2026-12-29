// K2: unresolved reference 'a' on receiver of type 'String'.
fun box(b: String.() -> String) { val a: (String) -> String = b; "2".a() }
