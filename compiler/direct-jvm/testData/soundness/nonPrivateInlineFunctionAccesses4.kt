// K2: non-private inline function accesses a private class 'P'.
private object P { val x = 1 }
private inline fun a() = P.x
internal inline fun c() = a()
