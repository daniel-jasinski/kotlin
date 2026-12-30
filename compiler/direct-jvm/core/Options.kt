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

    /** The Java version whose API the module sees, or null for all that the JDK has. */
    val release: Int?

    /** Whether code from before JVM defaults still finds the bodies of interface members in classes of their own. */
    val compatible: Boolean

    /** Whether what other modules see has to say its visibility and type. */
    val explicitApi: Boolean

    /** Whether the errors of later language versions are errors already. */
    val progressive: Boolean

    /** Whether each function tells its callers to use the result, unless it says something else. */
    val mustUse: Boolean

    /** Whether the copy function of a data class is as visible as the constructor. */
    val hidesCopies: Boolean

    /** Whether annotations made of those of JSR 305 decide what is null, and are not only a reason for warnings. */
    val strictJsr305: Boolean

    /** Where the code refuses a null that Java passes or returns. */
    val checksParameters: Boolean
    val checksResults: Boolean
    val checksReceivers: Boolean

    init {
        val progressive = "-progressive" in arguments
        val markers = HashSet<String>()
        var lambdas = false
        var sams = false
        var assertions = Assertions.LEGACY
        val friends = HashSet<Path>()
        var target: Int? = null
        var jdk: Path? = null
        var release: Int? = null
        var defaults: String? = null
        var oldDefaults: String? = null
        var explicitApi = false
        var mustUse = false
        var hidesCopies = false
        var strictJsr305 = false
        var parameters = true
        var results = true
        var receivers = true
        for (argument in arguments) {
            val value = argument.substringAfter('=', "")
            when (val name = argument.substringBefore('=')) {
                "-opt-in" -> markers.addAll(value.split(','))
                "-Xlambdas" -> lambdas = scheme(value)
                "-Xsam-conversions" -> sams = scheme(value)
                "-Xfriend-paths" -> value.split(',').filter { it.isNotEmpty() }.mapTo(friends) { ClassPath.key(Path.of(it)) }
                "-jvm-target" -> target = java(value)
                "-Xjdk-release" -> release = java(value)
                "-jdk-home" -> jdk = ClassPath.key(Path.of(value))
                "-Xassertions" -> assertions = Assertions.entries.find { it.name == value.uppercase().replace('-', '_') } ?: decline("option $argument")
                "-jvm-default" -> defaults = value
                "-Xjvm-default" -> oldDefaults = when (value) { "all" -> "no-compatibility"; "all-compatibility" -> "enable"; else -> decline("option $argument") }
                "-Xexplicit-api" -> explicitApi = when (value) { "strict" -> true; "warning", "disable" -> false; else -> decline("option $argument") }
                "-progressive" -> Unit
                // The checker itself only warns, and is there by default.
                "-Xreturn-value-checker" -> mustUse = when (value) { "full" -> true; "check", "default" -> false; else -> decline("option $argument") }
                "-Xconsistent-data-class-copy-visibility" -> hidesCopies = true
                "-Xjsr305" -> for (part in value.split(',')) if (part == "strict") strictJsr305 = true else if (part != "warn") decline("option $argument")
                "-Xno-param-assertions" -> parameters = false
                "-Xno-call-assertions" -> results = false
                "-Xno-receiver-assertions" -> receivers = false
                "-Xwarning-level" -> if (!value.endsWith(":warning") && !value.endsWith(":disabled")) decline("option $argument")
                "-XXLanguage" -> decline("option $argument")
                else -> {
                    val features = byOption[argument]
                    if (features != null) features.forEach { feature(it, progressive) }
                    else if (argument.startsWith("-XXLanguage:")) argument.substringAfter(':').let { if (it == "+DataClassCopyRespectsConstructorVisibility") hidesCopies = true else feature(it, progressive) }
                    else if (name !in silent) decline("option $argument")
                }
            }
        }
        this.optIn = markers
        this.lambdaClasses = lambdas
        this.samClasses = sams
        this.assertions = assertions
        this.friends = friends
        this.target = target ?: release ?: NEWEST
        this.jdk = jdk
        this.release = release
        if (release != null && release != this.target) decline("JVM target ${this.target} with the API of Java $release")
        this.compatible = when (defaults ?: oldDefaults) { null, "enable" -> true; "no-compatibility" -> false; else -> decline("option -jvm-default=$defaults") }
        this.explicitApi = explicitApi
        this.progressive = progressive
        this.mustUse = mustUse
        this.hidesCopies = hidesCopies
        this.strictJsr305 = strictJsr305
        this.checksParameters = parameters
        this.checksResults = results
        this.checksReceivers = receivers
    }

    private fun java(value: String): Int = value.toIntOrNull()?.takeIf { it in OLDEST..NEWEST } ?: decline("JVM target $value")

    private fun scheme(value: String): Boolean = when (value) { "class" -> true; "indy" -> false; else -> decline("option value $value") }

    private fun feature(flag: String, progressive: Boolean) {
        val name = flag.substring(1)
        val feature = LanguageFeature.fromString(name) ?: decline("language feature $flag")
        if (flag in warnings || flag[0] == '-' && checks.any { name.startsWith(it) }) return
        val enabled = LanguageVersionSettingsImpl.DEFAULT.supportsFeature(feature) || progressive && feature.actuallyEnabledInProgressiveMode
        if (enabled != (flag[0] == '+')) decline("language feature $flag")
    }

    private companion object {
        /** How the names of features begin that are nothing but errors. */
        val checks = listOf("Forbid", "Prohibit", "Report")

        /** Features that only add warnings. Without an error K2 accepts what it accepted before. */
        val warnings = setOf("+DeprecateNameMismatchInShortDestructuringWithParentheses", "+StrictEqualsForStructuralClasses")

        /** Options that are other names of language features. */
        val byOption = mapOf(
            "-Xcontext-parameters" to listOf("+ContextParameters"),
            "-Xexplicit-backing-fields" to listOf("+ExplicitBackingFields"),
            "-Xnested-type-aliases" to listOf("+NestedTypeAliases"),
            "-Xwhen-guards" to listOf("+WhenGuards"),
            "-Xnon-local-break-continue" to listOf("+BreakContinueInInlineLambdas"),
            "-Xmulti-dollar-interpolation" to listOf("+MultiDollarInterpolation"),
            "-Xannotation-target-all" to listOf("+AnnotationAllUseSiteTarget"),
            "-Xannotation-default-target=param-property" to listOf("+PropertyParamAnnotationDefaultTargetMode"),
            "-Xdata-flow-based-exhaustiveness" to listOf("+DataFlowBasedExhaustiveness"),
            "-Xallow-reified-type-in-catch" to listOf("+AllowReifiedTypeInCatchClause"),
            "-Xallow-contracts-on-more-functions" to listOf("+AllowCheckForErasedTypesInContracts", "+AllowContractsOnSomeOperators", "+AllowContractsOnPropertyAccessors"),
            "-Xallow-condition-implies-returns-contracts" to listOf("+ConditionImpliesReturnsContracts"),
            "-Xallow-holdsin-contract" to listOf("+HoldsInContracts"),
            "-Xname-based-destructuring=only-syntax" to listOf("+NameBasedDestructuring"),
            "-Xname-based-destructuring=name-mismatch" to listOf("+NameBasedDestructuring", "+DeprecateNameMismatchInShortDestructuringWithParentheses"),
            "-Xintrinsic-const-evaluation" to listOf("+IntrinsicConstEvaluation"),
            "-Xstrict-equality-for-structural-classes" to listOf("+StrictEqualsForStructuralClasses"),
        )

        /** Options that change neither what K2 accepts of sources and libraries that are fine without them, nor the classes. */
        val silent = setOf(
            "-nowarn", "-Wextra", "-Xexpect-actual-classes", "-Xsuppress-version-warnings", "-Xreport-all-warnings", "-Xrender-internal-diagnostic-names",
            "-Xdont-warn-on-error-suppression", "-Xskip-prerelease-check", "-Xskip-metadata-version-check", "-Xbackend-threads",
            "-Xdisable-default-scripting-plugin", "-Xdisable-standard-script",
        )
    }
}
