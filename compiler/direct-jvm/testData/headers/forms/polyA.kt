package forms.polyA
typealias HH = (Int) -> String
interface R<T>; interface RH : HH, R<RH> ; interface RS : R<RS>
fun f(h: HH?, g: RH, w: RS?): List<R<*>> = listOfNotNull(h?.let { when (it) { is RH -> it; else -> g } }, w?.let { it })
