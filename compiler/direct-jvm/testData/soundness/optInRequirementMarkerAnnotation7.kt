// K2: opt-in requirement marker annotation cannot be used on field.
@RequiresOptIn annotation class M
class K { @field:M val x = 1 }
