// K2: this annotation is not applicable to target 'top level property without backing field or delegate'. Applicable targets: field
@Target(AnnotationTarget.FIELD) annotation class A
@A val x: Int get() = 1
