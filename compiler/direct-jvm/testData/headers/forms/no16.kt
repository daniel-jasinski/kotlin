package forms.no16
interface I { fun z(): Int }
class E : I { external override fun z(): Int }
class G<T>(val t: T) { external fun z(t: T): T }
