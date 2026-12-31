package forms.tm1
interface H; interface RH : H { fun wi(): RH }; class R
fun poly(http: H?, ws: R?) = listOfNotNull(http?.let { when (it) { is RH -> it.wi(); else -> "a" to it } }, ws)
