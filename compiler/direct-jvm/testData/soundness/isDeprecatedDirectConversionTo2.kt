// K2: 'fun toChar(): Char' is deprecated. Direct conversion to Char is deprecated. Use toInt().toChar() or Char constructor instead.
class N : Number() { override fun toByte() = 1.toByte(); override fun toDouble() = 1.0; override fun toFloat() = 1f; override fun toInt() = 1; override fun toLong() = 1L; override fun toShort() = 1.toShort(); override fun toChar() = super.toChar() }
