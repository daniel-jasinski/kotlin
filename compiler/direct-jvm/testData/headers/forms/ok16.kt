package forms.ok16
interface P { fun getMetadata(): Any; fun metadata(f: () -> String): String = f() }
class C : P { override fun getMetadata() = metadata { "" } }
