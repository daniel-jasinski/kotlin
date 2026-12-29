// K2: calls to super in enum constructors are prohibited.
enum class E(x: Int) { A(1); constructor() : super() }
