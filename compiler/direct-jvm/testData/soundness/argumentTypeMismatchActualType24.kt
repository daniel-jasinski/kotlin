// K2: argument type mismatch: actual type is 'context(Int) (String, ??? (Unknown type for value parameter s)) -> Int', but 'context(Int) (Strin...
fun a(f: context(Int) (String) -> Int) = 1
fun h() = a { it.length }
fun i() = a { s -> s.length + contextOf<Int>() }
fun j() = a { a, s -> 1 }
