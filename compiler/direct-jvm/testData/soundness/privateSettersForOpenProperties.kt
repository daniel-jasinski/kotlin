// K2: private setters for open properties are prohibited.
interface I { var a: Int
 get() = 1
 private set(v) {} }
