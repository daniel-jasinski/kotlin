package forms.nx3
@Target(AnnotationTarget.FUNCTION) annotation class N(val x: Double)
@N(kotlin.math.PI) fun a() = 1
