// K2: base declaration of supertype 'I' needs opt-in. The declaration override must be annotated with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
interface I { @M val x: Int }; class K : I { override val x = 1 }
