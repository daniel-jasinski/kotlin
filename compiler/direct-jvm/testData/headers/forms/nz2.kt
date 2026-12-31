package forms.nz2
suspend inline fun <reified T> a(x: Any, b: () -> T): T = if (x is T) x else b()
suspend fun u() = a("") { "s" }
