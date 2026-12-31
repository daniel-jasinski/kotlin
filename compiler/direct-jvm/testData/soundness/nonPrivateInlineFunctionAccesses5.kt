// K2: non-private inline function accesses a private class 'C.Companion'.
class C { private companion object { fun z() = 1 }; private inline fun a() = z(); internal inline fun c() = a() }
