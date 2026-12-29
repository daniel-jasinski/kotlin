// K2: unresolved reference 'n' on receiver of type 'Any'.
fun g(a: Any?, i: Int) = 1; class O(val n: Int); fun f(p: Any, q: O): Int { var x = p; return g(x as O, run { x = 1; 1 }) + x.n }
