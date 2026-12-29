// K2: const 'val' has type 'UIntRange'. Only primitive types and 'String' are allowed.
const val a = 1.5.toUInt()
const val b = 1u.toString()
const val c = "a" + 1u + 2UL
const val d = 1u == 2u
const val e = 3u.compareTo(2u)
const val f = 3u.inv()
const val g = 1u..2u
