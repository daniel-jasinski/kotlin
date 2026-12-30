// OPT_IN_REQUIREMENT_MARKER_IS_DEPRECATED_ERROR
// OPT_IN: Risky
@RequiresOptIn
@Deprecated("no longer needed", level = DeprecationLevel.ERROR)
annotation class Risky

fun box(): String = "OK"
