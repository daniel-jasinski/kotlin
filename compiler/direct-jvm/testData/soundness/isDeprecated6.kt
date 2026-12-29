// K2: 'annotation class C : Annotation' is deprecated.
@Deprecated("", level = DeprecationLevel.ERROR) annotation class C
@C fun f() = 1
