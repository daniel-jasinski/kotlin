package sample.flow

fun reverseGuard(text: String?): Int {
    if (null == text) return -1
    return text.length
}

fun elvisExit(text: String?): Int {
    text ?: return -1
    return text.length
}

fun grouped(text: String?): Int {
    if ((text != null) && text.length > 0) return text.length
    return 0
}

fun optional(flag: Boolean, text: String) = if (flag) text else null

fun choose(index: Int, text: String) = when (index) {
    0 -> text
    1 -> null
    else -> text
}

fun fallback(text: String?, other: String?): String? = text ?: other

sealed interface Status
class On : Status
class Off : Status

fun label(status: Status) = when (status) {
    is On -> "yes"
    is Off -> "no"
}
