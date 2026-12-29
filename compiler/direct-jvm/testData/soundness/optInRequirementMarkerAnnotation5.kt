// K2: opt-in requirement marker annotation cannot be used on parameter.
@RequiresOptIn annotation class M
class K(@M val x: Int)
