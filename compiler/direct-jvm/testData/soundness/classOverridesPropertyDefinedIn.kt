// K2: class 'C' overrides 'var' property 'var x: Int' defined in 'A' with inherited 'val' property 'val x: Int' defined in 'B'.
interface A { var x: Int }
open class B { val x: Int = 1 }
class C : B(), A
