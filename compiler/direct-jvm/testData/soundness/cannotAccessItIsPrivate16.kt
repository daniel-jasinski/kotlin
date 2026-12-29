// K2: cannot access 'class Nested : Any': it is private in 'K'.
class K { private class Nested }
fun g() = K::Nested.name
