// K2: this annotation is not applicable to target 'top level property with backing field'. Applicable targets: getter
@Target(AnnotationTarget.PROPERTY_GETTER) annotation class A
@A val x: Int = 1
