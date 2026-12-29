// K2: opt-in requirement marker annotation cannot be used on getter.
@RequiresOptIn annotation class M
@M val x = 1
@get:M val y = 1
