// K2: syntax error: There should be no space or comments before '@' in label reference.
@Target(AnnotationTarget.EXPRESSION) @Retention(AnnotationRetention.SOURCE) annotation class A
fun f(): Int { return @A 1 }
