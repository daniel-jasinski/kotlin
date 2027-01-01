package org.jetbrains.kotlin.direct.gradle

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

/** The oldest Java that keeps the profiles of methods too. What an older one keeps is hardly worth the training. */
private const val JAVA = 25

/** What the compiler is trained on: its own code. */
private const val SAMPLES = "training/"
private const val ROUNDS = 3

/** Archives that no process has used for so long belong to a Java or a compiler that is gone. */
private const val DAYS = 30L

/** Training never takes this long. */
private const val MINUTES = 5L

/**
 * The classes of the compiler as a file that the JVM maps when it starts. It
 * fits one build of Java and one class path, which are part of its name. The
 * JVM checks both again, and with [VERIFY] the content. It starts without a
 * file that it rejects.
 */
internal class Archive(directory: File, classpath: List<String>) {
    private val file: File

    init {
        val key = MessageDigest.getInstance("SHA-256")
        val jars = classpath.map(::File).map { "${it.path} ${it.length()} ${it.lastModified()}" }
        for (part in listOf(System.getProperty("java.home"), System.getProperty("java.vm.version"), System.getProperty("os.arch")) + jars) key.update((part + "\n").toByteArray())
        file = File(directory, key.digest().take(12).joinToString("") { "%02x".format(it) } + ".archive")
    }

    val exists get() = file.isFile

    /** Whether this process shows that no other one can use the file. A process without the file has the archive that comes with Java. */
    private val rejected get() = "sharing" !in System.getProperty("java.vm.info")

    /** The argument that has a process use the file. */
    fun use(): String {
        file.setLastModified(System.currentTimeMillis())
        return "-XX:AOTCache=$file"
    }

    /** Runs the compiler with the arguments of the process that is to use the file, and writes it if there is none to use. */
    fun create(arguments: List<String>) {
        if (exists && !rejected) return
        val directory = file.parentFile
        directory.mkdirs()
        directory.listFiles().orEmpty().filter { it.lastModified() < System.currentTimeMillis() - TimeUnit.DAYS.toMillis(DAYS) }.forEach { it.delete() }
        val work = Files.createTempDirectory("direct-jvm").toFile()
        val written = File(directory, "${file.name}.${ProcessHandle.current().pid()}")
        try {
            val command = listOf(java, "-XX:AOTCacheOutput=$written") + arguments + listOf("org.jetbrains.kotlin.direct.gradle.ArchiveKt", work.path)
            val process = ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            process.outputStream.close()
            if (!process.waitFor(MINUTES, TimeUnit.MINUTES)) process.destroyForcibly().waitFor()
            else if (process.exitValue() == 0 && written.length() > 0) Files.move(written.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } finally {
            written.delete()
            work.deleteRecursively()
        }
    }

    companion object {
        /** Without it a damaged file can give the compiler wrong data. */
        const val VERIFY = "-XX:+VerifySharedSpaces"
        val supported = Runtime.version().feature() >= JAVA
        val java: String get() = File(System.getProperty("java.home"), "bin/java").path
    }
}

/** Compiles the samples in the directory of the argument, so that the JVM sees what the compiler needs. */
fun main(args: Array<String>) {
    val work = Path.of(args[0])
    val classpath = System.getProperty("java.class.path").split(File.pathSeparator)
    val sources = ArrayList<String>()
    java.util.zip.ZipFile(classpath.first()).use { jar ->
        for (entry in jar.entries()) if (entry.name.startsWith(SAMPLES) && !entry.isDirectory) {
            val source = work.resolve(entry.name.removePrefix(SAMPLES))
            jar.getInputStream(entry).use { Files.copy(it, source) }
            sources.add(source.toString())
        }
    }
    val compilation = Compilation(Semaphore(1))
    repeat(ROUNDS) {
        val output = work.resolve("$it").toString()
        val answer = compilation.compile(classpath, "training", sources, listOf("-jvm-target=17", "-jdk-home=" + System.getProperty("java.home")), output, output)
        if (!answer.key) error(answer.value)
    }
}
