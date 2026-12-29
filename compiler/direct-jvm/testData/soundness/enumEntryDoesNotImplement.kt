// K2: enum entry 'E.A' does not implement abstract member
enum class E { A { }, B { override fun f() {} }; abstract fun f() }
