// K2: this annotation is not applicable to target 'value parameter'. Applicable targets: field
@Target(AnnotationTarget.FIELD) @Retention(AnnotationRetention.SOURCE) annotation class F
fun t() { fun f(@F x: Int) = x }
