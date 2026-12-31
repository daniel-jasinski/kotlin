package forms.tm2
interface H; interface RH : H { fun wi(): RH }; class R : H
fun p(l: List<H>) = l
fun poly(http: H?, ws: R?) = p(listOfNotNull(http?.let { when (it) { is RH -> it.wi(); else -> object : H {} } }, ws?.let { it }))
