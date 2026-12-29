// K2: 'public' function exposes its 'private-in-file' parameter type 'A'.
private interface A { fun x() = 1 }
fun f(a: A) {}
