// K2: class 'C' overrides 'var' property 'var x: Int' defined in 'A' with inherited 'val' property 'val x: Int' defined in 'B'.
interface A { var x: Int }
open class B { open val x: Int = 1 }
abstract class C : B(), A
