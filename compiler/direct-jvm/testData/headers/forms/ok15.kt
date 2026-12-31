package forms.ok15
interface P { fun getMetadata(): Any; fun Metadata(f: () -> String): String = f() }
class C : P { override fun getMetadata() = Metadata { "" } }
