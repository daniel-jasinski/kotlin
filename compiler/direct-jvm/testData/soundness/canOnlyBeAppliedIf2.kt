// K2: '@JvmField' can only be applied if all interface companion properties are 'public final val' annotated with '@JvmField'.
interface L { companion object { val a = 1; @JvmField val A by lazy { 1 } } }
