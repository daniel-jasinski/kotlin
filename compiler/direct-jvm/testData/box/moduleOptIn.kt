// OPT_IN: Risky
@RequiresOptIn
annotation class Risky

@Risky
class Sharp { fun cut() = "OK" }

// The option -opt-in names the marker, so that nothing here has to.
fun make() = Sharp()

fun box(): String = make().cut()
