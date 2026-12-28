package sample.contracts

data class Token(override val position: Int, override val label: String, override val visible: Boolean) : Positioned, Flag
class Title(override val label: String) : HasLabel
fun viewLabel(value: Positioned): String = value.label
fun viewPosition(value: Positioned): Int = value.position
fun labelOf(value: Token): String = value.label
fun actionCode(action: Action): Int = action.code
fun visible(value: Flag): Boolean = value.visible
