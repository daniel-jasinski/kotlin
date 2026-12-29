// K2: 'public' function exposes its 'private-in-class' return type argument 'Nested'.
class K { private class Nested }
fun g() = K.Nested::class
