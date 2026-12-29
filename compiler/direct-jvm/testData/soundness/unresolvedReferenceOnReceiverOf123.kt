// K2: unresolved reference 'compile' on receiver of type 'String'.
import java.util.regex.Pattern
val Pattern: String = "x"
fun t() = Pattern.compile("x")
