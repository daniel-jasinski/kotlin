// K2: variable expected.
class C { var x = 1 }
fun t(c: C?) { l@ c?.x = 2 }
