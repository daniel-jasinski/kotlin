// K2: this annotation is not applicable to target 'top level function'. Applicable targets: class
@Target(AnnotationTarget.CLASS) annotation class A
@A fun f() {}
