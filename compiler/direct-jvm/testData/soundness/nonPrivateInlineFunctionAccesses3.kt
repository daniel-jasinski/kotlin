// K2: non-private inline function accesses a private class 'P'.
private class P { fun x() = 1 }
private inline fun a(x: Any) = x is P
internal inline fun c() = a(1)
