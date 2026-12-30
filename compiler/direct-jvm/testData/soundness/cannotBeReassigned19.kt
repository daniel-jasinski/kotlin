// K2: 'val' cannot be reassigned.
class A(n: Int) { val w: Int
init { try { w = 1 } catch (e: Exception) { }; { 1 }(); w = 1 } }
