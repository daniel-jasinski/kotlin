// K2: one type argument expected for 'inner class Base<T> : Any'.
class H { open inner class Base<T>(val t: T); inner class I : Base("a") }
