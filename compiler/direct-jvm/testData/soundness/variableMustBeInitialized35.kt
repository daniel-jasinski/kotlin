// K2: variable 'Pattern' must be initialized.
import java.util.regex.Pattern
val strs: List<String> = listOf("a")
val Pattern: List<Pattern> = strs.map(Pattern::compile)
