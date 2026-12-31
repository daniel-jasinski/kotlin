package forms.na4
class Ctx { val loc = "" }
interface I { fun m(c: Ctx): String? }
class C(val g: (Ctx.() -> String?)?) : I {
    override fun m(c: Ctx) = (g ?: { loc.trim() }).invoke(c)
}
