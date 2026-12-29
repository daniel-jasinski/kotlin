// K2: this class or interface requires opt-in to be implemented. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@SubclassOptInRequired(M::class) interface I
class K : I
