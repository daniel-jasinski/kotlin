// K2: smart cast to 'Int' is impossible, because 'n' is a mutable property that could be mutated concurrently.
class O(var n: Int?); fun f(p: O?): Int { if (p?.n != null) return p.n; return 0 }
