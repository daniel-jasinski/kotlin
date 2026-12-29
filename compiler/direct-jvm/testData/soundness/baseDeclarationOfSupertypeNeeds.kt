// K2: base declaration of supertype 'C' needs opt-in. The declaration override must be annotated with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
open class C { @M open fun g() = 1 }; class D : C() { override fun g() = 2 }
