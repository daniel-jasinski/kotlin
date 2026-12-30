// K2: 'val' cannot be reassigned.
class A(n: Int) { val w: Int
init { if (n > 1) { w = 1 }; { w }(); w = 1 } }
