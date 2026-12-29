// K2: annotation argument must be a compile-time constant.
@Target(AnnotationTarget.CLASS) annotation class A(val x: String)
const val M = "WARNING"
@Deprecated("x", level = DeprecationLevel.ERROR) class D
@Deprecated("x", level = DeprecationLevel.valueOf("ERROR")) class E
