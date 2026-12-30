// K2: '@JvmField' can only be applied if all interface companion properties are 'public final val' annotated with '@JvmField'.
interface L { companion object { @JvmField val A = 1; @JvmField val B = listOf(A); fun g() = A + 1; val c get() = 1 } }
