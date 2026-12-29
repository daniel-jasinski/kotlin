// K2: multiple potential context arguments for 'a: Int' in scope.
context(a: Int) fun f(): Int = 1
context(b: Int) fun Int.g() = f()
