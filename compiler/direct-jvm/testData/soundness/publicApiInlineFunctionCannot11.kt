// K2: public-API inline function cannot access non-public-API inline function as it could transitively access non-public-API declarations.
open class Ele; class Dc(var s: String) : Ele()
class P {
  inline fun <T : Ele> T.wr(action: T.() -> Unit): T = inC("O", action)
  private inline fun <T : Ele> T.inC(c: String, action: T.() -> Unit): T { action(); return this }
  fun r(d: Dc) = d.wr { s = "OK" }.s
}
fun box() = P().r(Dc(""))
