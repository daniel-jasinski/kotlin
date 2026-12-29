// K2: opt-in requirement marker annotation cannot be used on getter.
@RequiresOptIn annotation class M
class P { var x: Int = 1
 @M get }
