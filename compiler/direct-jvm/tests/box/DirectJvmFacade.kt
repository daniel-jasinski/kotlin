import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.net.URLClassLoader
import org.jetbrains.kotlin.builtins.DefaultBuiltIns
import org.jetbrains.kotlin.cli.jvm.config.jvmClasspathRoots
import org.jetbrains.kotlin.cli.jvm.config.jvmModularRoots
import org.jetbrains.kotlin.codegen.JvmBackendClassResolver
import org.jetbrains.kotlin.codegen.state.GenerationState
import org.jetbrains.kotlin.descriptors.impl.ModuleDescriptorImpl
import org.jetbrains.kotlin.fileClasses.JvmSimpleFileClassInfo
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.kotlin.storage.LockBasedStorageManager
import org.jetbrains.kotlin.test.backend.codegenSuppressionChecker
import org.jetbrains.kotlin.test.directives.JvmEnvironmentConfigurationDirectives.JDK_KIND
import org.jetbrains.kotlin.test.directives.LanguageSettingsDirectives
import org.jetbrains.kotlin.test.model.AbstractTestFacade
import org.jetbrains.kotlin.test.model.ArtifactKinds
import org.jetbrains.kotlin.test.model.BinaryArtifacts
import org.jetbrains.kotlin.test.model.JvmClassFileArtifact
import org.jetbrains.kotlin.test.model.ResultingArtifact
import org.jetbrains.kotlin.test.model.SourceFileInfo
import org.jetbrains.kotlin.test.model.SourcesKind
import org.jetbrains.kotlin.test.model.TestArtifactKind
import org.jetbrains.kotlin.test.model.TestFile
import org.jetbrains.kotlin.test.model.TestModule
import org.jetbrains.kotlin.test.services.CompilationStage
import org.jetbrains.kotlin.test.services.TestServices
import org.jetbrains.kotlin.test.services.compilerConfigurationProvider
import org.jetbrains.kotlin.test.services.getKtSourceFilesForSourceFiles
import org.jetbrains.kotlin.test.services.isKtFile
import org.jetbrains.kotlin.test.services.isKtsFile
import org.jetbrains.kotlin.test.services.javaFiles
import org.jetbrains.kotlin.test.services.sourceFileProvider
import org.jetbrains.kotlin.test.services.toLightTreeShortName

/** The class files arrive finished, so no handler has IR classes to look up. */
private object NoIrClasses : JvmBackendClassResolver {
    override fun resolveToClasses(type: Type): List<IrClass> = emptyList()
}

/** The direct compiler, or this harness, refused the module. [stage] groups refusals in the report. */
class DirectDeclined(val stage: String, reason: String) : RuntimeException("$stage: $reason")

/** What the facade saw during the current test. The runner resets it before each test. */
object DirectRun {
    var reachedFacade = false
    var admittedModules = 0
    var mutedForJvm = false

    fun reset() {
        reachedFacade = false
        admittedModules = 0
        mutedForJvm = false
    }
}

/**
 * Loads the direct compiler in a class loader that shares only the JDK with
 * the test framework. `direct.jvm.classpath` names the bridge, the compiler
 * and its libraries. `direct.jvm.cache` is where it keeps classpath indexes.
 */
private object DirectCompiler {
    private const val DECLINED = "direct-jvm declined: "

    private val bridge: Any by lazy {
        val urls = System.getProperty("direct.jvm.classpath").split(File.pathSeparator).map { File(it).toURI().toURL() }
        val loader = URLClassLoader(urls.toTypedArray(), ClassLoader.getPlatformClassLoader())
        loader.loadClass("DirectBridge").getConstructor(String::class.java).newInstance(System.getProperty("direct.jvm.cache"))
    }
    private val entry: Method by lazy { bridge.javaClass.getMethod("compile", Array<String>::class.java) }

    fun compile(classpath: List<File>, module: String, sources: List<File>): Map<String, ByteArray> {
        val request = listOf(classpath.joinToString(File.pathSeparator) { it.absolutePath }, module) + sources.map { it.absolutePath }
        val result = try {
            entry.invoke(bridge, request.toTypedArray())
        } catch (e: InvocationTargetException) {
            val cause = e.targetException
            val message = cause.message
            if (cause !is UnsupportedOperationException || message == null || !message.startsWith(DECLINED)) throw cause
            val detail = message.removePrefix(DECLINED)
            throw DirectDeclined(detail.substringBefore(": "), detail.substringAfter(": "))
        }
        return (result as Map<*, *>).entries.associate { (path, bytes) -> path as String to bytes as ByteArray }
    }
}

/**
 * Compiles a test module from source to class files with the direct compiler,
 * in place of the four K2 steps. The result is an ordinary
 * [JvmClassFileArtifact], so the framework's JVM handlers and its handling of
 * dependencies between test modules work unchanged.
 *
 * The direct compiler has no language flags, reads no Java sources and always
 * compiles against the running JDK. A module that needs any of those is
 * declined here, before the compiler sees it.
 */
class DirectJvmFacade(private val testServices: TestServices) : AbstractTestFacade<ResultingArtifact.Source, BinaryArtifacts.Jvm>() {
    override val inputKind: TestArtifactKind<ResultingArtifact.Source> get() = SourcesKind
    override val outputKind: TestArtifactKind<BinaryArtifacts.Jvm> get() = ArtifactKinds.Jvm

    override fun shouldTransform(module: TestModule): Boolean = true

    override fun transform(module: TestModule, inputArtifact: ResultingArtifact.Source): BinaryArtifacts.Jvm {
        DirectRun.reachedFacade = true
        if (testServices.codegenSuppressionChecker.failuresInModuleAreIgnored(module)) DirectRun.mutedForJvm = true
        declineUnsupportedSetup(module)
        val kotlin = module.files.filter { it.isKtFile }
        val configuration = try {
            testServices.compilerConfigurationProvider.getCompilerConfiguration(module, CompilationStage.FIRST)
        } catch (e: DirectDeclined) {
            throw e
        } catch (e: Exception) {
            throw DirectDeclined("harness", "${e.javaClass.simpleName}: ${e.message.orEmpty().lineSequence().firstOrNull().orEmpty()}")
        }
        val sources = kotlin.map { testServices.sourceFileProvider.getOrCreateRealFileForSourceFile(it) }
        // With a modular JDK the framework registers the standard library as a module root, not a classpath root.
        val classpath = (configuration.jvmModularRoots + configuration.jvmClasspathRoots).distinct().filter { it.exists() }
        val output = DirectCompiler.compile(classpath, module.name, sources)
        DirectRun.admittedModules++

        val state = GenerationState(
            testServices.compilerConfigurationProvider.getProject(module),
            ModuleDescriptorImpl(Name.special("<${module.name}>"), LockBasedStorageManager.NO_LOCKS, DefaultBuiltIns.Instance),
            configuration,
            jvmBackendClassResolver = NoIrClasses,
        )
        // The only public way to put finished bytes into a ClassFileFactory. The name describes its first use.
        for ((path, bytes) in output) state.factory.addSerializedBuiltinsPackageMetadata(path, bytes)
        return JvmClassFileArtifact(state.factory, facadeInfos(kotlin, output.keys))
    }

    private fun declineUnsupportedSetup(module: TestModule) {
        val directives = module.directives
        if (module.javaFiles.isNotEmpty()) throw DirectDeclined("setup", "Java sources")
        if (module.files.any { it.isKtsFile }) throw DirectDeclined("setup", "script")
        if (module.dependsOnDependencies.isNotEmpty()) throw DirectDeclined("setup", "multiplatform module")
        if (directives[JDK_KIND].isNotEmpty()) throw DirectDeclined("setup", "specific JDK")
        val flags = directives[LanguageSettingsDirectives.LANGUAGE].isNotEmpty() ||
            directives[LanguageSettingsDirectives.API_VERSION].isNotEmpty() ||
            directives[LanguageSettingsDirectives.LANGUAGE_VERSION].isNotEmpty()
        if (flags) throw DirectDeclined("setup", "language flags")
    }

    private fun facadeInfos(files: List<TestFile>, outputs: Set<String>): List<SourceFileInfo> {
        val sourceFiles = testServices.sourceFileProvider.getKtSourceFilesForSourceFiles(files, keepNonKtFiles = false)
        return files.mapNotNull { file ->
            val text = testServices.sourceFileProvider.getContentOfSourceFile(file)
            val pack = packageDirective.find(text)?.groupValues?.get(1).orEmpty().replace("`", "")
            val name = file.toLightTreeShortName().removeSuffix(".kt").replaceFirstChar { it.uppercase() } + "Kt"
            val facade = if (pack.isEmpty()) name else "$pack.$name"
            if ("${facade.replace('.', '/')}.class" !in outputs) return@mapNotNull null
            SourceFileInfo(sourceFiles.getValue(file), JvmSimpleFileClassInfo(FqName(facade), false))
        }
    }

    private companion object {
        val packageDirective = Regex("""(?m)^\s*package\s+([\w.`]+)""")
    }
}
