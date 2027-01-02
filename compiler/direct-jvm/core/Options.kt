package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.config.LanguageFeature
import org.jetbrains.kotlin.config.LanguageVersionSettingsImpl
import java.nio.file.Path

private const val OLDEST = 8
private const val NEWEST = 25

/** What `assert` compiles to, by the name of the K2 option. */
enum class Assertions { LEGACY, JVM, ALWAYS_ENABLE, ALWAYS_DISABLE }

/** One of the source sets that a multiplatform module is made of. It sees the declarations of its [parents] and of theirs. */
class Fragment(val name: String, val sources: Set<Path>, val parents: List<Fragment>) {
    /** The fragment and all that it sees. */
    val seen: Set<Fragment> by lazy(LazyThreadSafetyMode.NONE) { parents.flatMapTo(linkedSetOf(this)) { it.seen } }
}

/**
 * How to compile a module, read from the [arguments] of the K2 command line.
 * An option that this compiler does not follow is declined, and so is a
 * language feature that is not as the language version has it.
 */
class Options(internal val arguments: List<String> = emptyList()) {
    /** The markers that need no opt-in in the module. */
    val optIn: Set<String>

    /** Whether the plugin for kotlinx.serialization is there. */
    val serialization: Boolean

    /** Whether the plugin for Compose is there. Of its work this compiler does what code without composable functions needs. */
    val compose: Boolean

    /** Whether that plugin runs before the one for kotlinx.serialization. K2 starts with the last one. */
    val composesFirst: Boolean

    /** The annotation that gives a class the members of a data class, if the plugin for Poko is there. */
    val poko: String?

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

    /** Whether `val (a, b)` takes the properties of these names and not the components. */
    val destructuresByName: Boolean

    /** Whether `[…]` can be more than the argument of an annotation, which also changes how it is resolved there. */
    val literals: Boolean

    /** Whether the copy function of a data class is as visible as the constructor. */
    val hidesCopies: Boolean

    /** Whether annotations made of those of JSR 305 decide what is null, and are not only a reason for warnings. */
    val strictJsr305: Boolean

    /** Where the code refuses a null that Java passes or returns. */
    val checksParameters: Boolean
    val checksResults: Boolean
    val checksReceivers: Boolean

    /** The source sets of a multiplatform module, each after those that it sees, so that the last is that of the JVM. Empty for any other module. */
    val fragments: List<Fragment>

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
        var literals = false
        var byName = false
        var hidesCopies = false
        var strictJsr305 = false
        var parameters = true
        var results = true
        var receivers = true
        var multiplatform = false
        val names = ArrayList<String>()
        var serialization = false
        var compose = false
        var composesFirst = false
        var poko = false
        var pokoAnnotation = "dev/drewhamilton/poko/Poko"
        val homes = ArrayList<String>()
        val edges = ArrayList<String>()
        val common = ArrayList<String>()
        for (argument in arguments) {
            val value = argument.substringAfter('=', "")
            when (val name = argument.substringBefore('=')) {
                "-opt-in" -> markers.addAll(value.split(','))
                "-Xlambdas" -> lambdas = scheme(value)
                "-Xsam-conversions" -> sams = scheme(value)
                "-Xfriend-paths" -> value.split(',').filter { it.isNotEmpty() }.mapTo(friends) { ClassPath.key(Path.of(it)) }
                "-jvm-target" -> target = java(value)
                "-Xjdk-release" -> release = java(if (value == "8") "1.8" else value)
                "-jdk-home" -> jdk = ClassPath.key(Path.of(value))
                "-Xassertions" -> assertions = Assertions.entries.find { it.name == value.uppercase().replace('-', '_') } ?: decline("option $argument")
                "-jvm-default" -> defaults = value
                "-Xjvm-default" -> oldDefaults = when (value) { "all" -> "no-compatibility"; "all-compatibility" -> "enable"; else -> decline("option $argument") }
                "-Xexplicit-api" -> explicitApi = when (value) { "strict" -> true; "warning", "disable" -> false; else -> decline("option $argument") }
                // A source that is in such a package is refused all the same.
                "-progressive", "-Xallow-kotlin-package" -> Unit
                "-Xcollection-literals" -> literals = true
                "-Xname-based-destructuring" -> if (value == "complete") byName = true else (byOption[argument] ?: decline("option $argument")).forEach { feature(it, progressive) }
                "-language-version", "-api-version" -> if (value != LanguageVersionSettingsImpl.DEFAULT.languageVersion.versionString) decline("option $argument")
                // The checker itself only warns, and is there by default.
                "-Xreturn-value-checker" -> mustUse = when (value) { "full" -> true; "check", "default" -> false; else -> decline("option $argument") }
                "-Xconsistent-data-class-copy-visibility" -> hidesCopies = true
                "-Xjsr305" -> for (part in value.split(',')) if (part == "strict") strictJsr305 = true else if (part != "warn") decline("option $argument")
                "-Xno-param-assertions" -> parameters = false
                "-Xplugin" -> for (jar in value.split(',')) when {
                    isSerialization(jar) -> serialization = true
                    isCompose(jar) -> { compose = true; composesFirst = serialization }
                    Path.of(jar).fileName.toString() == POKO_PLUGIN -> poko = true
                    else -> decline("option $argument")
                }
                "-P" -> for (part in value.split(',')) if (part.startsWith("plugin:dev.drewhamilton.poko:")) when (part.substringBefore('=').substringAfterLast(':')) {
                    "enabled" -> if (part.substringAfter('=') != "true") decline("option $argument")
                    "pokoAnnotation" -> pokoAnnotation = part.substringAfter('=')
                    // Only an editor asks for something else.
                    "firIdeMode" -> Unit
                    else -> decline("option $argument")
                } else if (part.substringBefore('=') !in composing) decline("option $argument")
                "-Xno-call-assertions" -> results = false
                "-Xno-receiver-assertions" -> receivers = false
                "-Xwarning-level" -> if (!value.endsWith(":warning") && !value.endsWith(":disabled")) decline("option $argument")
                "-Xmulti-platform" -> multiplatform = true
                "-Xfragments" -> names.addAll(value.split(','))
                "-Xfragment-sources" -> homes.addAll(value.split(','))
                "-Xfragment-refines" -> edges.addAll(value.split(','))
                "-Xcommon-sources" -> common.addAll(value.split(','))
                "-XXLanguage" -> decline("option $argument")
                else -> {
                    val features = byOption[argument]
                    if (features != null) features.forEach { feature(it, progressive) }
                    else if (argument.startsWith("-XXLanguage:")) when (val flag = argument.substringAfter(':')) {
                        "+DataClassCopyRespectsConstructorVisibility" -> hidesCopies = true
                        "+EnableNameBasedDestructuringShortForm" -> byName = true
                        else -> feature(flag, progressive)
                    }
                    else if (name !in silent) decline("option $argument")
                }
            }
        }
        this.optIn = markers
        this.serialization = serialization
        this.compose = compose
        this.composesFirst = composesFirst
        this.poko = pokoAnnotation.takeIf { poko }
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
        this.literals = literals
        this.destructuresByName = byName
        this.hidesCopies = hidesCopies
        this.strictJsr305 = strictJsr305
        this.checksParameters = parameters
        this.checksResults = results
        this.checksReceivers = receivers
        this.fragments = if (multiplatform) fragments(names, homes, edges, common) else emptyList()
        if (!multiplatform && names.size + homes.size + edges.size + common.size > 0) decline("source sets of a module for one platform")
    }

    /** Puts the source sets in order. Of all that is unusual about them, K2 has something to say. */
    private fun fragments(names: List<String>, homes: List<String>, edges: List<String>, common: List<String>): List<Fragment> {
        // Without names there are the sources of all platforms and those of this one, which are the ones that no option mentions.
        if (names.isEmpty()) {
            if (homes.isNotEmpty() || edges.isNotEmpty()) decline("source sets without names")
            val shared = Fragment("common", common.mapTo(HashSet()) { ClassPath.key(Path.of(it)) }, emptyList())
            return listOf(shared, Fragment("", emptySet(), listOf(shared)))
        }
        if (names.toSet().size != names.size) decline("source sets of one name")
        fun pair(text: String): Pair<String, String> {
            val at = text.indexOf(':')
            if (at < 0 || text.substring(0, at) !in names) decline("source set $text")
            return text.substring(0, at) to text.substring(at + 1)
        }
        val sources = homes.map(::pair).groupBy({ it.first }) { ClassPath.key(Path.of(it.second)) }
        if (sources.values.sumOf { it.size } != sources.values.flatten().toSet().size) decline("file in two source sets")
        val above = edges.map(::pair).groupBy({ it.first }) { it.second }
        val made = LinkedHashMap<String, Fragment>()
        val open = HashSet<String>()
        fun make(name: String): Fragment = made[name] ?: run {
            if (name !in names || !open.add(name)) decline("order of the source sets")
            Fragment(name, sources[name].orEmpty().toSet(), above[name].orEmpty().map(::make)).also { made[name] = it }
        }
        names.forEach(::make)
        val leaf = made.values.singleOrNull { f -> made.values.none { f in it.parents } } ?: decline("several source sets for the platform")
        return (made.values - leaf) + leaf
    }

    private fun java(value: String): Int = (if (value == "1.8") OLDEST else value.toIntOrNull()?.takeIf { it > OLDEST })?.takeIf { it <= NEWEST } ?: decline("JVM target $value")

    /** Whether a compiler plugin is that for kotlinx.serialization, going by the name of its file. */
    private fun isSerialization(jar: String): Boolean = Path.of(jar).fileName.toString().let { it.startsWith("kotlin-serialization") || it.startsWith("kotlinx-serialization-compiler-plugin") }

    private fun isCompose(jar: String): Boolean = Path.of(jar).fileName.toString().startsWith("kotlin-compose-compiler-plugin")

    private fun scheme(value: String): Boolean = when (value) { "class" -> true; "indy" -> false; else -> decline("option value $value") }

    private fun feature(flag: String, progressive: Boolean) {
        val name = flag.substring(1)
        val feature = LanguageFeature.fromString(name) ?: decline("language feature $flag")
        if (flag in warnings || flag[0] == '-' && checks.any { name.startsWith(it) }) return
        val enabled = LanguageVersionSettingsImpl.DEFAULT.supportsFeature(feature) || progressive && feature.actuallyEnabledInProgressiveMode
        if (enabled != (flag[0] == '+')) decline("language feature $flag")
    }

    companion object {
        /** Whether the [argument] only names files that are sources anyway. */
        internal fun listsSources(argument: String) = argument.startsWith("-Xfragment-sources=") || argument.startsWith("-Xcommon-sources=")

        /** The release of the Poko plugin that this compiler does the same as. */
        private const val POKO_PLUGIN = "poko-compiler-plugin-0.23.2.jar"

        /** Options of the Compose plugin that are about nothing but composable functions. */
        private val composing = listOf("sourceInformation", "traceMarkersEnabled", "generateFunctionKeyMetaClasses", "generateFunctionKeyMetaAnnotations", "nonSkippingGroupOptimization", "featureFlag", "targetRuntimeVersion", "suppressKotlinVersionCompatibilityCheck")
            .mapTo(HashSet()) { "plugin:androidx.compose.compiler.plugins.kotlin:$it" }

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
