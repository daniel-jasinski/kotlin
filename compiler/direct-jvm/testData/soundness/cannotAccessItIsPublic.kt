// K2: cannot access 'K.constructor(): K.Nested': it is public in 'K.Nested'.
class K { private inner class Nested }
fun g() = K::Nested
