// K2: 'class C : Any' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.ERROR) class C { fun g(): C = this }
