// K2: this annotation is not applicable to target 'local variable'. Applicable targets: function
@Target(AnnotationTarget.FUNCTION) annotation class A
fun f(): Int { @A val x = 1; return x }
