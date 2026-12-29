// K2: this annotation is not applicable to target 'value parameter'. Applicable targets: property
@Target(AnnotationTarget.PROPERTY) annotation class A
fun f(@A x: Int) = x
