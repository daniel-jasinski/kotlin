// K2: this annotation is not applicable to target 'member property with backing field'. Applicable targets: function
@Target(AnnotationTarget.FUNCTION) annotation class M
class P { @M val x: Int = 1 }
