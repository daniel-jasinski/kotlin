// K2: unresolved reference 'n' on receiver of type 'Any'.
class O(val n: Int) { fun g(a: Int) = n }; fun f(p: Any, q: O): Int { var x = p; if ((x is O) == run { x = 1; true }) return x.n; return 1 }
