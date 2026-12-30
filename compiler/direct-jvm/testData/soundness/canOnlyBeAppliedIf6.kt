// K2: '@JvmField' can only be applied if all interface companion properties are 'public final val' annotated with '@JvmField'.
interface L { companion object { @JvmField val A = 1; const val B = 2 } }
