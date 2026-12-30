package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.config.LanguageFeature
import org.jetbrains.kotlin.config.LanguageVersionSettingsImpl
import java.nio.file.Path

/** The classes of a file form a nest, which Java 11 introduced. */
private const val OLDEST = 11
private const val NEWEST = 25

/** What `assert` compiles to, by the name of the K2 option. */
enum class Assertions { LEGACY, JVM, ALWAYS_ENABLE, ALWAYS_DISABLE }

/**
 * How to compile a module, read from the [arguments] of the K2 command line.
 * An option that this compiler does not follow is declined, and so is a
 * language feature that is not as the language version has it.
 */
class Options(arguments: List<String> = emptyList()) {
    /** The markers that need no opt-in in the module. */
    val optIn: Set<String>

    /** Whether a lambda gets a class of its own that knows how it looks in the source. */
    val lambdaClasses: Boolean

    /** Whether each implementation of a functional interface by a function is a class. */
    val samClasses: Boolean
    val assertions: Assertions

    /** The entries of the class path whose internal declarations the module sees as its own. */
    val friends: Set<Path>

    /** The Java version whose class files come out. */
    val target: Int

    /** The JDK whose classes the module sees, or null for the running one. */
    val jdk: Path?

    init {
        val markers = HashSet<String>()
        var lambdas = false
        var sams = false
        var assertions = Assertions.LEGACY
        val friends = HashSet<Path>()
        var target = NEWEST
        var jdk: Path? = null
        for (argument in arguments) {
            val value = argument.substringAfter('=', "")
            when (argument.substringBefore('=')) {
                "-opt-in" -> markers.addAll(value.split(','))
                "-Xlambdas" -> lambdas = scheme(value)
                "-Xsam-conversions" -> sams = scheme(value)
                "-Xfriend-paths" -> value.split(',').filter { it.isNotEmpty() }.mapTo(friends) { ClassPath.key(Path.of(it)) }
                "-jvm-target" -> target = value.toIntOrNull()?.takeIf { it in OLDEST..NEWEST } ?: decline("JVM target $value")
                "-jdk-home" -> jdk = ClassPath.key(Path.of(value))
                "-Xassertions" -> assertions = Assertions.entries.find { it.name == value.uppercase().replace('-', '_') } ?: decline("option $argument")
                else -> if (argument.startsWith("-XXLanguage:")) feature(argument.substringAfter(':')) else decline("option $argument")
            }
        }
        this.optIn = markers
        this.lambdaClasses = lambdas
        this.samClasses = sams
        this.assertions = assertions
        this.friends = friends
        this.target = target
        this.jdk = jdk
    }

    private fun scheme(value: String): Boolean = when (value) { "class" -> true; "indy" -> false; else -> decline("option value $value") }

    private fun feature(flag: String) {
        val name = flag.substring(1)
        val feature = LanguageFeature.fromString(name) ?: decline("language feature $flag")
        // This one only adds warnings, and without an error K2 accepts what it accepted before.
        if (flag == "+DeprecateNameMismatchInShortDestructuringWithParentheses" || flag[0] == '-' && checks.any { name.startsWith(it) }) return
        if (LanguageVersionSettingsImpl.DEFAULT.supportsFeature(feature) != (flag[0] == '+')) decline("language feature $flag")
    }
    /** How the names of features begin that are nothing but errors. */
    private val checks get() = listOf("Forbid", "Prohibit", "Report")
}
