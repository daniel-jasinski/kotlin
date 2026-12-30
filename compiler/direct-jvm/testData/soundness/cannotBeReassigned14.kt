// K2: 'val' cannot be reassigned.
class A(n: Int) { val w: Int
init { for (i in 0..n) { w = 1 }; w = 1 } }
