package forms.na14
import java.lang.reflect.*
fun f(m: Field) { class F(private val f: Field) : AnnotatedElement by f { override fun toString() = f.toString() }; F(m).annotations }
