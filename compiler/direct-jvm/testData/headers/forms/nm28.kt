package forms.nm28
const val M = "x"
@Deprecated("$M use", ReplaceWith("a()")) fun b() = 1
@Deprecated("x", ReplaceWith("a()", "kotlin.a"), DeprecationLevel.HIDDEN) fun b2() = 1
@Deprecated(message = "x", replaceWith = ReplaceWith("StdioServerTransport(input = inputStream, output = outputStream)"), level = DeprecationLevel.HIDDEN) fun b3() = 1
@Deprecated("x" + M, ReplaceWith("a()", "kotlin.a"), DeprecationLevel.HIDDEN) fun b4() = 1
