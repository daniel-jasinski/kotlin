// K2: right-hand side has an anonymous type. Specify the type explicitly.
interface I1
interface I2
val a by lazy { object : I1, I2 {} }
