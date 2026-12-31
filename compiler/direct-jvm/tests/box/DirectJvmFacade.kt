import org.jetbrains.kotlin.builtins.DefaultBuiltIns
import org.jetbrains.kotlin.codegen.JvmBackendClassResolver
import org.jetbrains.kotlin.codegen.state.GenerationState
import org.jetbrains.kotlin.descriptors.impl.ModuleDescriptorImpl
import org.jetbrains.kotlin.fileClasses.JvmSimpleFileClassInfo
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.load.kotlin.PackagePartClassUtils
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.storage.LockBasedStorageManager
import org.jetbrains.kotlin.test.backend.codegenSuppressionChecker
import org.jetbrains.kotlin.test.java.JavaCompilerFacade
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
import org.jetbrains.kotlin.test.services.TestServices
import org.jetbrains.kotlin.test.services.compilerConfigurationProvider
import org.jetbrains.kotlin.test.services.isLeafModuleInMppGraph
import org.jetbrains.kotlin.test.services.getKtSourceFilesForSourceFiles
import org.jetbrains.kotlin.test.services.sourceFileProvider
import org.jetbrains.kotlin.test.services.toLightTreeShortName
import org.jetbrains.org.objectweb.asm.Type

/** The class files arrive finished, so no handler has IR classes to look up. */
private object NoIrClasses : JvmBackendClassResolver {
    override fun resolveToClasses(type: Type): List<IrClass> = emptyList()
}

/** What the facade saw during a test. The runner takes a new one for each test, which runs on one thread. */
class DirectRun {
    var reachedFacade = false
    var admittedModules = 0
    var mutedForJvm = false
    var otherShape = false

    companion object {
        private val runs = ThreadLocal.withInitial { DirectRun() }
        val current: DirectRun get() = runs.get()
        fun start(): DirectRun = DirectRun().also { runs.set(it) }
    }
}

/**
 * Compiles a test module from source to class files with the direct compiler,
 * in place of the four K2 steps. The result is an ordinary
 * [JvmClassFileArtifact], so the framework's JVM handlers and its handling of
 * dependencies between test modules work unchanged. The Java sources of the
 * module are compiled against it afterwards, as upstream does it.
 */
class DirectJvmFacade(private val testServices: TestServices, private val share: Share) : AbstractTestFacade<ResultingArtifact.Source, BinaryArtifacts.Jvm>() {
    override val inputKind: TestArtifactKind<ResultingArtifact.Source> get() = SourcesKind
    override val outputKind: TestArtifactKind<BinaryArtifacts.Jvm> get() = ArtifactKinds.Jvm

    override fun shouldTransform(module: TestModule): Boolean {
        DirectRun.current.reachedFacade = true
        // The other source sets of a multiplatform module are part of the one for the JVM.
        if (!module.isLeafModuleInMppGraph(testServices)) return false
        return share.has(module, testServices)
    }

    override fun transform(module: TestModule, inputArtifact: ResultingArtifact.Source): BinaryArtifacts.Jvm {
        val run = DirectRun.current
        if (testServices.codegenSuppressionChecker.failuresInModuleAreIgnored(module)) run.mutedForJvm = true
        if (wantsOtherShape(module)) run.otherShape = true
        val input = directInput(testServices, module)
        val output = DirectCompiler.compile(input)
        run.admittedModules++

        val state = GenerationState(
            testServices.compilerConfigurationProvider.getProject(module),
            ModuleDescriptorImpl(Name.special("<${module.name}>"), LockBasedStorageManager.NO_LOCKS, DefaultBuiltIns.Instance),
            input.configuration,
            jvmBackendClassResolver = NoIrClasses,
        )
        // The only public way to put finished bytes into a ClassFileFactory. The name describes its first use.
        for ((path, bytes) in output) state.factory.addSerializedBuiltinsPackageMetadata(path, bytes)
        JavaCompilerFacade(testServices).compileJavaFiles(module, input.configuration, state.factory)
        return JvmClassFileArtifact(state.factory, facadeInfos(input.kotlinFiles, output.keys))
    }

    private fun facadeInfos(files: List<TestFile>, outputs: Set<String>): List<SourceFileInfo> {
        val sourceFiles = testServices.sourceFileProvider.getKtSourceFilesForSourceFiles(files, keepNonKtFiles = false)
        return files.mapNotNull { file ->
            val text = testServices.sourceFileProvider.getContentOfSourceFile(file)
            val pack = packageDirective.find(text)?.groupValues?.get(1).orEmpty().replace("`", "")
            val name = fileName.find(text)?.groupValues?.get(1) ?: PackagePartClassUtils.getFilePartShortName(file.toLightTreeShortName())
            val facade = if (pack.isEmpty()) name else "$pack.$name"
            if ("${facade.replace('.', '/')}.class" !in outputs) return@mapNotNull null
            SourceFileInfo(sourceFiles.getValue(file), JvmSimpleFileClassInfo(FqName(facade), false))
        }
    }

    private companion object {
        val packageDirective = Regex("""(?m)^\s*package\s+([\w.`]+)""")
        val fileName = Regex("""@file:(?:kotlin\.jvm\.)?JvmName\("([^"$]+)"\)""")
    }
}
