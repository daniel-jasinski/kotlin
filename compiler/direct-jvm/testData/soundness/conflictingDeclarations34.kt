// K2: conflicting declarations:
class K { fun q() = 1 }
val K = K()
fun i(): () -> Int = K::q
