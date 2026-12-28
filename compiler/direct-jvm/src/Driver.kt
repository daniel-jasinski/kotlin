import org.jetbrains.kotlin.parsing.DirectParser
import java.io.File
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat

private val threads=ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
private val os=ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
data class Clock(val cpu:Long=threads.currentThreadCpuTime,val wall:Long=System.nanoTime(),val proc:Long=os.processCpuTime,val alloc:Long=threads.currentThreadAllocatedBytes) {
    fun report(mod:String,fork:String,round:Int,phase:String,start:Clock) {
        println(listOf(mod,fork,round,phase,cpu-start.cpu,wall-start.wall,proc-start.proc,alloc-start.alloc).joinToString(","))
    }
}
private fun parameterType(p:Parameter, ty:Ty):String {
    if(!p.many) return ty.toString()
    if(p.type.key in listOf("kotlin/Int","kotlin/Long","kotlin/Byte","kotlin/Short","kotlin/Double","kotlin/Float","kotlin/Char","kotlin/Boolean") && !p.type.nullable)
        return p.type.key+"Array"
    return "kotlin/Array<out $ty>"
}
fun Session.records():String = buildString {
    for (r in references) append(listOf("R",r.tree.file,r.tree.begin[r.node],r.tree.end[r.node],r.id,r.type).joinToString("\t")).append('\n')
    for (s in sites) {
        val d=s.def
        // Both the implicit subject read and the condition have their own types at this span.
        if(d.origin=="when") append(listOf("T",s.t.file,s.t.begin[s.at],s.t.end[s.at],"WHEN_SUBJECT",s.type).joinToString("\t")).append('\n')
        append(listOf("Q",s.t.file,s.t.begin[s.at],s.t.end[s.at],if (d.called) "F" else "V",d.name,d.id,s.type,
            s.dispatch ?: "-",s.extension ?: "-",d.tree?.file ?: "-",d.start,d.finish,s.names.joinToString("|"),
            s.inputs.indices.joinToString("|") { parameterType(d.params.first { p -> p.name==s.names[it] },s.inputs[it]) },
            s.formals.indices.joinToString("|") { parameterType(d.params[it],s.formals[it]) },d.params.joinToString("|") { it.name },
            d.params.joinToString("|") { (if(it.many) 2 else 0).plus(if(it.optional) 1 else 0).toString() },d.origin,s.extensionSignature(index) ?: "-").joinToString("\t"))
        append('\n')
    }
    for (f in module.files) for ((n,ty) in f.t.inferred.withIndex()) if (ty!=null) {
        append(listOf("T",f.t.file,f.t.begin[n],f.t.end[n],f.t.kind[n],ty).joinToString("\t")).append('\n')
    }
    for (b in bodies) {
        val d=b.d
        append(listOf("B",d.tree!!.file,d.start,d.finish,d.name,b.result,b.checked).joinToString("\t"))
        append('\n')
    }
}
fun main(args:Array<String>) {
    check(threads.isThreadAllocatedMemoryEnabled && threads.isThreadCpuTimeEnabled)
    val mod=args[0]
    val fork=args.getOrNull(1) ?: "check"
    val warm=args.getOrNull(2)?.toInt() ?: 0
    val rounds=args.getOrNull(3)?.toInt() ?: 1
    val start=Clock()
    val light=System.getenv("PARSER")=="light"
    val raw=System.getenv("LIBRARY")=="raw"
    fun run() {
        val ready=Clock()
        ready.report(mod,fork,-1,"runtime",start)
        val cp=File("work/$mod.cp").readText()
        val snapshot=if(raw) null else BuildSnapshot.capture(cp)
        val pool=ResidentLibraries()
        val hashed=Clock()
        val loaded=if(snapshot==null) readLibrary(cp) else pool.acquire(snapshot)
        val indexed=Clock()
        hashed.report(mod,fork,-1,"key",ready)
        indexed.report(mod,fork,-1,"index",hashed)
        indexed.report(mod,fork,-1,"library",ready)
        val dir=Path.of(File("work/$mod.root").readText().trim())
        val src=Files.walk(dir).use { it.filter { p -> p.toString().endsWith(".kt") }.sorted().toList() }
        check(src.isNotEmpty())
        var digest=""
        for (i in -warm until rounds) {
            val startPass=Clock()
            val library=if(snapshot==null) loaded else pool.acquire(snapshot)
            val a=Clock()
            val parser=if(light) null else DirectParser()
            val trees=src.map { readTree(it.toString(),parser) }
            val b=Clock()
            val module=Module(trees,library)
            val c=Clock()
            val session=Session(module)
            session.analyze()
            val d=Clock()
            a.report(mod,fork,i,"resident",startPass)
            b.report(mod,fork,i,"parse",a)
            c.report(mod,fork,i,"headers",b)
            d.report(mod,fork,i,"resolve",c)
            d.report(mod,fork,i,"source",startPass)
            val results=session.records()
            val hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(results.toByteArray()))
            if (digest.isEmpty()) {
                digest=hash
                System.err.println("$mod $fork $hash files="+trees.size+" nodes="+trees.sumOf { it.size }+" classes="+library.classes.size+" members="+library.total+" sourceMembers="+module.index.total+" sites="+session.sites.size+" named="+session.bodies.size)
                System.err.println(session.issues.entries.sortedByDescending { it.value }.take(18))
                File("work/$mod.$fork.out").writeText(results)
            }
            check(hash==digest) { "Nonrepeatable result $mod $i" }
        }
    }
    if(light) environment { run() } else run()
}
