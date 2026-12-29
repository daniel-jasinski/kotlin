// K2: cannot infer type for type parameter 'A'. Specify it explicitly.
context(a: String) fun f() { val x: String = contextOf() }
