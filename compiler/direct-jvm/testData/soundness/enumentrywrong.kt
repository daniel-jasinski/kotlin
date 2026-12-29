// K2: this annotation is not applicable to target 'enum entry'. Applicable targets: class
@Target(AnnotationTarget.CLASS) annotation class A
enum class E { @A X, Y }
