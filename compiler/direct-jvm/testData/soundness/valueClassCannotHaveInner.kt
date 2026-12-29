// K2: value class cannot have inner classes.
@JvmInline value class V(val x: Int) { inner class I }
