// K2: this annotation is not applicable to target 'getter' and use-site target '@get'. Applicable targets: property
@Target(AnnotationTarget.PROPERTY) annotation class A
@get:A val x: Int = 1
