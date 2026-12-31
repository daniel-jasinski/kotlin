// K2: non-private inline function accesses a private class 'D.E'.
class D { private class E; private inline fun e(x: Any) = x is E; internal inline fun g(x: Any) = e(x) }
