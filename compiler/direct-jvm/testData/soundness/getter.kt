// K2: redeclaration:
@Target(AnnotationTarget.PROPERTY_GETTER) annotation class A
@A val x: Int = 1
@Target(AnnotationTarget.PROPERTY_GETTER) annotation class A
@get:A val x: Int = 1
