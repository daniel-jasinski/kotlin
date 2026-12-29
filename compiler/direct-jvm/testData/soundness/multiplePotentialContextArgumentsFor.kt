// K2: multiple potential context arguments for 'a: Number' in scope.
context(a: Number) fun f() = a
context(a: Int, b: Long) fun g() = f()
