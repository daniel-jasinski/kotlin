// K2: repeated annotation '@/Jr' cannot be used on a declaration that is annotated with its container annotation '@/Jc'.
annotation class Jc(val value: Array<Jr>)
@JvmRepeatable(Jc::class) annotation class Jr(val i: Int)
@Jr(1) @Jr(2) @Jc([]) class X
