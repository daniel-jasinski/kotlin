// K2: 'public' function exposes its 'private-in-file' parameter type 'A'.
private interface A
class F { fun g(a: A) {} }
