// K2: conflicting declarations:
class K { fun q() = 1 }
val K = K()
fun h() = K::q
fun i(): (K) -> Int = K::q
