// K2: argument type mismatch: actual type is 'Int', but 'String' was expected.
class H { abstract inner class Base<T>(t: T); inner class I : Base<String>(1) }
