// K2: class 'C' must override 'f' because it inherits multiple interface methods for it.
interface A { fun f(x: Int = 1) {} }
interface B { fun f(x: Int = 1) }
abstract class C : A, B
