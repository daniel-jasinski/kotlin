package sample.contracts

interface HasLabel {
    val label: String
}
interface Left : HasLabel
interface Right : HasLabel
interface Positioned : Left, Right {
    val position: Int
}
interface Flag {
    val visible: Boolean
}
sealed interface Action {
    val code: Int
    data class Retry(override val code: Int) : Action
    data class Stop(override val code: Int) : Action
}
