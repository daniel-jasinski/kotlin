package sample.rejected
sealed interface Status
class On : Status
class Off : Status
fun label(status: Status) = when (status) {
    is On -> "yes"
}
