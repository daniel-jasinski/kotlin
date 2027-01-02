package org.jetbrains.kotlin.direct.gradle

import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile
import org.gradle.api.Action
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.logging.Logging
import org.gradle.api.provider.Provider
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import org.gradle.api.tasks.StopExecutionException
import org.jetbrains.kotlin.cli.common.arguments.K2JVMCompilerArguments
import org.jetbrains.kotlin.compilerRunner.ArgumentUtils
import org.jetbrains.kotlin.gradle.dsl.jvm.JvmTargetValidationMode
import org.jetbrains.kotlin.gradle.plugin.getKotlinPluginVersion
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/** The compiler follows the rules of this version alone, and the plugin uses internals of its Gradle plugin. */
private const val KOTLIN = "2.5.0"
private const val LANGUAGE = "2.5"

/** The oldest Java that the compiler runs on. */
private const val JAVA = 17

/** How the names of directories start that keep the classes of a module until the compiler has accepted it. */
private const val STAGED = "direct"

/** How the names of the compiler plugins start that the compiler knows. Of the second it does a part, and refuses what needs the rest. */
private val KNOWN = listOf("kotlin-serialization", "kotlin-compose-compiler-plugin", "poko-compiler-plugin-0.23.2.jar")

/** Options that builds give as two arguments. */
private val SPLIT = setOf("-P", "-opt-in")
private const val SERVICES = "META-INF/services/"
private const val PLUGIN = "org.jetbrains.kotlin.compiler.plugin."

/** Lets the direct compiler try each compilation of Kotlin for the JVM before K2. */
class DirectJvmPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        if (project.providers.gradleProperty("direct.jvm").orNull == "false") return
        for (id in listOf("org.jetbrains.kotlin.jvm", "org.jetbrains.kotlin.multiplatform")) project.pluginManager.withPlugin(id) { attach(project) }
    }

    private fun attach(project: Project) {
        val version = project.getKotlinPluginVersion()
        if (version != KOTLIN) {
            project.logger.warn("The direct JVM compiler needs Kotlin $KOTLIN, and $project has $version. K2 compiles it.")
            return
        }
        val report = project.gradle.sharedServices.registerIfAbsent("directJvm", Report::class.java) {}
        val rewritten = project.objects.property(Boolean::class.javaObjectType).convention(false)
        for (id in listOf("org.jetbrains.kotlinx.atomicfu", "kotlinx-atomicfu")) project.pluginManager.withPlugin(id) { rewritten.set(true) }
        val archives = project.gradle.gradleUserHomeDir.resolve("caches/direct-jvm")
        project.tasks.withType(KotlinCompile::class.java).configureEach {
            // The task for the stubs of kapt is one of these too, but writes no classes.
            if (it.javaClass.superclass == KotlinCompile::class.java) {
                it.usesService(report)
                it.doFirst(DirectAttempt(report, rewritten, archives))
            }
        }
    }
}

/** Counts what the direct compiler accepted, and says so when the build ends. */
abstract class Report : BuildService<BuildServiceParameters.None>, AutoCloseable {
    private val refused = ConcurrentHashMap<String, String>()
    private val accepted = ConcurrentHashMap.newKeySet<String>()

    fun accept(task: String) { accepted.add(task) }
    fun refuse(task: String, reason: String) { refused[task] = reason }

    override fun close() {
        val all = accepted.size + refused.size
        if (all == 0) return
        val logger = Logging.getLogger(Report::class.java)
        logger.lifecycle("Direct JVM compiler: ${accepted.size} of $all Kotlin compilations" + if (refused.isEmpty()) "." else ", K2 the others. --info says why.")
        for ((task, reason) in refused.toSortedMap()) logger.info("K2 compiled $task: $reason")
    }
}

/**
 * Compiles the module of a task and ends the task. When the compiler refuses
 * it or fails, nothing has changed yet, and the action of K2 goes on.
 */
internal class DirectAttempt(private val report: Provider<Report>, private val rewritten: Provider<Boolean>, private val archives: File) : Action<Task> {
    override fun execute(task: Task) {
        task as KotlinCompile
        if (task.sources.isEmpty) return
        try {
            attempt(task)
        } catch (e: Refusal) {
            report.get().refuse(task.path, e.message!!)
            return
        } catch (e: Exception) {
            task.logger.info("The direct JVM compiler failed", e)
            report.get().refuse(task.path, "failure: " + e.toString().lineSequence().first())
            return
        }
        report.get().accept(task.path)
        throw StopExecutionException("the direct JVM compiler compiled the module")
    }

    private fun attempt(task: KotlinCompile) {
        // A build that was cancelled can have left one, and its compilation can still write there.
        task.temporaryDir.listFiles().orEmpty().filter { it.name.startsWith(STAGED) }.forEach { it.deleteRecursively() }
        val staged = Files.createTempDirectory(task.temporaryDir.toPath(), STAGED).toFile()
        val destination = task.destinationDirectory.get().asFile
        val same = CompilerProcess.compile(request(task, destination, staged), archives).mapTo(HashSet()) { destination.resolve(it) }
        // Without its caches K2 starts anew when it is the one to compile next.
        for (state in listOf(task.taskBuildCacheableOutputDirectory, task.taskBuildLocalStateDirectory)) empty(state.get().asFile)
        // Gradle does not have to read again what nothing touches.
        destination.mkdirs()
        destination.walkBottomUp().filter { it != destination && it !in same && !(it.isDirectory && it.list()!!.isNotEmpty()) }.forEach(::delete)
        for (file in staged.walk().filter { it.isFile }) {
            val place = destination.resolve(file.relativeTo(staged)).toPath()
            Files.createDirectories(place.parent)
            Files.move(file.toPath(), place)
        }
        staged.deleteRecursively()
    }

    private fun empty(directory: File) {
        directory.mkdirs()
        for (file in directory.listFiles()!!) if (!file.deleteRecursively()) error("$file cannot be deleted")
    }

    private fun delete(file: File) { if (!file.delete()) error("$file cannot be deleted") }

    private fun request(task: KotlinCompile, destination: File, output: File): Request {
        if (Runtime.version().feature() < JAVA) refuse("Gradle runs on Java older than $JAVA")
        if (!task.scriptSources.isEmpty) refuse("scripts")
        if (rewritten.get()) refuse("atomicfu, which looks for the instructions of K2")
        // They can expect to run after the compilation, and the end of the task would skip them.
        if (task.actions.size > 2) refuse("other actions on the task")
        val compiler = task.defaultCompilerClasspath.files
        if (task.kotlinCompilerVersion.orNull?.toString() != KOTLIN || compiler.none { it.name == "kotlin-compiler-embeddable-$KOTLIN.jar" }) refuse("other version of the compiler")

        val arguments = task.createCompilerArguments()
        val target = arguments.jvmTarget ?: refuse("no JVM target")
        // K2's action reports it.
        val java = task.associatedJavaCompileTaskTargetCompatibility.orNull
        if (task.jvmTargetValidationMode.get() == JvmTargetValidationMode.ERROR && java != null && java != target) refuse("different target of the Java code")
        // Only the plugins for scripts are there in every build.
        val (known, plugins) = arguments.pluginClasspaths.map(::File).filter { jar -> scripting.none { jar.name.startsWith(it) } && isPlugin(jar) }.partition { jar -> KNOWN.any { jar.name.startsWith(it) } }
        plugins.firstOrNull()?.let { refuse("compiler plugin ${it.name}") }

        val options = arrayListOf("-jvm-target=$target", "-jdk-home=${task.defaultKotlinJavaToolchain.get().buildJvm.get().javaHome}")
        arguments.optIn.mapTo(options) { "-opt-in=$it" }
        known.mapTo(options) { "-Xplugin=$it" }
        arguments.pluginOptions.mapTo(options) { "-P=$it" }
        options.add("-Xfriend-paths=" + arguments.friendPaths.joinToString(","))
        val classpath = arguments.classpath.orEmpty().split(File.pathSeparator).filter { it.isNotEmpty() }
        val module = arguments.moduleName ?: refuse("no module name")
        val flags = ArrayList<String>()
        val sources = ArrayList<String>()
        for (argument in arguments.freeArgs) when {
            argument.startsWith("-") -> flags += argument
            flags.lastOrNull() in SPLIT -> flags += "${flags.removeLast()}=$argument"
            argument.endsWith(".kt") || argument.endsWith(".java") -> sources += argument
            else -> refuse("argument $argument")
        }
        // The compiler gives no warnings. All that is left after this is for it to follow or to refuse.
        val default = K2JVMCompilerArguments()
        arguments.jvmTarget = default.jvmTarget
        arguments.pluginClasspaths = default.pluginClasspaths
        arguments.pluginOptions = default.pluginOptions
        arguments.optIn = default.optIn
        arguments.friendPaths = default.friendPaths
        arguments.classpath = default.classpath
        arguments.moduleName = default.moduleName
        arguments.destination = default.destination
        arguments.noStdlib = default.noStdlib
        arguments.noReflect = default.noReflect
        arguments.suppressWarnings = default.suppressWarnings
        arguments.verbose = default.verbose
        arguments.extraWarnings = default.extraWarnings
        arguments.allowNoSourceFiles = default.allowNoSourceFiles
        if (arguments.languageVersion == LANGUAGE) arguments.languageVersion = default.languageVersion
        if (arguments.apiVersion == LANGUAGE) arguments.apiVersion = default.apiVersion
        arguments.freeArgs = emptyList()
        // A value can come as an argument of its own.
        for (argument in ArgumentUtils.convertArgumentsToStringList(arguments)) if (argument.startsWith("-")) options += argument else options += "${options.removeLast()}=$argument"
        options += flags
        return Request(compiler.map { it.path }, classpath, module, sources, options, destination.path, output.path)
    }

    /**
     * Whether K2 finds a plugin in a file: it looks for services and for nothing
     * else. KSP has a file without any here, and does its work in a task before.
     */
    private fun isPlugin(file: File): Boolean = when {
        file.isDirectory -> File(file, SERVICES).listFiles().orEmpty().any { it.name.startsWith(PLUGIN) }
        file.isFile -> ZipFile(file).use { jar -> jar.entries().asSequence().any { it.name.startsWith(SERVICES + PLUGIN) } }
        else -> false
    }

    private val scripting get() = listOf("kotlin-scripting-", "kotlin-script-runtime-", "kotlin-stdlib-", "kotlin-reflect-", "kotlinx-coroutines-core-", "annotations-")
}

/** Why K2 has to compile a module. */
internal class Refusal(message: String) : Exception(message)

internal fun refuse(reason: String): Nothing = throw Refusal(reason)
