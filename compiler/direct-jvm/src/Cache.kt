import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.*
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.HexFormat

private const val SCHEMA="kotlin-2.5/metadata-v18"
private fun sha()=MessageDigest.getInstance("SHA-256")

// Include entry boundaries, precedence and paths relative to each class root.
// Never trust timestamps. Input files are immutable for the duration of a pass.
fun cacheKey(cp:String, flags:String=System.getenv("CACHE_FLAGS").orEmpty()):String {
    val digest=sha()
    val key=DataOutputStream(DigestOutputStream(OutputStream.nullOutputStream(),digest))
    val buffer=ByteArray(65536)
    fun content(path:Path) {
        key.writeLong(Files.size(path))
        Files.newInputStream(path).use { input ->
            while(true) {
                val n=input.read(buffer)
                if(n<0) break
                key.write(buffer,0,n)
            }
        }
    }
    key.writeUTF(SCHEMA)
    content(Path.of(System.getProperty("java.home"),"lib","modules"))
    key.writeUTF(flags)
    val toolchain=flags.substringBefore('|').split(File.pathSeparator)+
        flags.substringAfter('|',"").split(' ').filter { it.startsWith("-Xplugin=") }.map { it.substringAfter('=') }
    for (p in toolchain) if (p.isNotBlank()) content(Path.of(p))
    for (entry in cp.trim().split(File.pathSeparator)) {
        val root=Path.of(entry)
        if(Files.isDirectory(root)) {
            key.writeByte(1)
            Files.walk(root).use { paths ->
                paths.filter { it.toString().endsWith(".class") }.sorted().forEach { p ->
                    key.writeUTF(root.relativize(p).toString())
                    content(p)
                }
            }
            key.writeUTF("")
        } else {
            require(entry.endsWith(".jar")) { "Unexpected classpath entry $entry" }
            key.writeByte(2)
            content(root)
        }
    }
    return HexFormat.of().formatHex(digest.digest())
}

private class Encoder {
    private val strings=LinkedHashMap<String,Int>()
    private val types=LinkedHashMap<Ty,Int>()
    private fun symbol(s:String)=strings.getOrPut(s) { strings.size }
    private fun type(t:Ty):Int {
        types[t]?.let { return it }
        symbol(t.key)
        t.parameterName?.let(::symbol)
        t.args.forEach(::type)
        val id=types.size
        types[t]=id
        return id
    }
    private fun DataOutputStream.str(s:String?)=writeInt(if(s==null) -1 else symbol(s))
    private fun DataOutputStream.ty(t:Ty?)=writeInt(if(t==null) -1 else type(t))
    private fun DataOutputStream.bindings(map:Map<String,Ty>) {
        writeInt(map.size)
        for ((key,value) in map) { str(key); ty(value) }
    }
    private fun DataOutputStream.definition(d:Def) {
        check(d.tree==null && d.body<0 && d.node<0)
        str(d.name); str(d.kind); str(d.id); str(d.origin)
        str(d.jvm?.owner)
        d.jvm?.let { str(it.name); str(it.descriptor); str(it.inlineOwner); writeBoolean(it.operator) }
        ty(d.type); ty(d.ext)
        writeBoolean(d.restricted)
        writeInt(d.params.size)
        for (p in d.params) {
            str(p.name); ty(p.type); writeBoolean(p.optional); writeBoolean(p.many)
        }
        bindings(d.vars.mapKeys { it.key.key })
    }
    fun encode(index:Index,key:String):ByteArray {
        check(index.loadOwner==null && index.parent==null)
        val body=ByteArrayOutputStream()
        val defs=ByteArrayOutputStream()
        val members=DataOutputStream(defs)
        with(DataOutputStream(body)) {
            writeInt(index.classes.size)
            for(c in index.classes.values) {
                str(c.key); str(c.flavor); str(c.companionName); ty(c.underlying)
                writeInt(c.params.size); c.params.forEach { str(it.key) }
                writeInt(c.variance.size); c.variance.forEach { writeByte(it.ordinal) }
                writeInt(c.parents.size); c.parents.forEach { ty(it) }
            }
            writeInt(index.names.size)
            for ((k,v) in index.names) { str(k); str(v) }
            bindings(index.aliases)
            writeInt(index.total)
            writeInt(index.members.size)
            for ((owner,groups) in index.members) {
                str(owner); writeInt(defs.size())
                members.writeInt(groups.values.sumOf { it.size })
                for (group in groups.values) for (d in group) members.definition(d)
            }
        }
        val payload=ByteArrayOutputStream()
        with(DataOutputStream(payload)) {
            write(HexFormat.of().parseHex(key))
            writeInt(strings.size)
            for (s in strings.keys) {
                val bytes=s.toByteArray()
                writeInt(bytes.size); write(bytes)
            }
            writeInt(types.size)
            for (t in types.keys) {
                str(t.key); str(t.parameterName)
                writeBoolean(t.nullable); writeBoolean(t.receiverFunction); writeBoolean(t.platform); writeBoolean(t.enhanced)
                writeInt(t.args.size); t.args.forEach { ty(it) }
            }
            body.writeTo(this)
            defs.writeTo(this)
        }
        return payload.toByteArray()
    }
}

private class DecoderView(val input:ByteBuffer) {
    private val strings=Array(input.int) {
        val count=input.int
        String(input.array(),input.position(),count,Charsets.UTF_8).also { input.position(input.position()+count) }
    }
    private val types=ArrayList<Ty>()
    private fun str()=strings[input.int]
    private fun opt()=strings.getOrNull(input.int)
    private fun ty()=types[input.int]
    private fun flag()=input.get().toInt()!=0
    private fun bindings():Map<String,Ty> {
        val size=input.int
        if(size==0) return emptyMap()
        val result=LinkedHashMap<String,Ty>()
        repeat(size) { result[str()]=ty() }
        return result
    }
    private fun owner(name:String,at:Int):MutableMap<String,MutableList<Def>> {
        input.position(at)
        val groups=HashMap<String,MutableList<Def>>()
        repeat(input.int) {
            val member=str()
            val kind=str()
            val id=str()
            val origin=str()
            val method=opt()?.let { LibraryMethod(it,str(),str(),opt(),flag()) }
            val result=ty()
            val receiver=types.getOrNull(input.int)
            val restricted=flag()
            val params=List(input.int) { Parameter(str(),ty(),flag(),flag()) }
            val d=Def(name,member,kind,result,params,receiver,bindings().mapKeys { Ty(it.key) },restricted=restricted,id=id,origin=origin,jvm=method)
            groups.getOrPut(member) { ArrayList() }.add(d)
        }
        return groups
    }
    fun index():Index {
        repeat(input.int) {
            val name=str()
            val label=opt()
            val nullable=flag()
            val function=flag()
            val platform=flag()
            val enhanced=flag()
            val args=List(input.int) { ty() }
            types.add(Ty(name,args,nullable,label,function,platform,enhanced))
        }
        val result=Index()
        repeat(input.int) {
            val name=str()
            val flavor=str()
            val companion=opt()
            val underlying=types.getOrNull(input.int)
            val c=ClassInfo(name,List(input.int){Ty(str())},flavor)
            c.variance = List(input.int) { Variance.entries[input.get().toInt()] }
            c.underlying=underlying
            c.companionName=companion
            repeat(input.int) { c.parents.add(ty()) }
            result.classes[name]=c
        }
        repeat(input.int) { result.names[str()]=str() }
        result.aliases.putAll(bindings())
        result.total=input.int
        val offsets=HashMap<String,Int>()
        repeat(input.int) { offsets[str()]=input.int }
        val start=input.position()
        result.loadOwner={ name -> offsets[name]?.let { owner(name,start+it) } }
        return result
    }
}

fun readSnapshot(file:Path,key:String):Index? {
    if(!Files.isRegularFile(file)) return null
    val data=Files.readAllBytes(file)
    if(data.size<64) return null
    val n=data.size-32
    val digest=sha()
    digest.update(data,0,n)
    if(!digest.digest().contentEquals(data.copyOfRange(n,data.size))) return null
    if(!HexFormat.of().parseHex(key).contentEquals(data.copyOfRange(0,32))) return null
    val input=ByteBuffer.wrap(data,0,n)
    input.position(32)
    return DecoderView(input).index()
}

fun cachedLibrary(cp:String,key:String,root:Path=Path.of("work/cache")):Index {
    val file=root.resolve("$key.idx")
    val existing=readSnapshot(file,key)
    if(existing!=null) {
        System.err.println("index hit $key")
        existing.binaries=LibraryBinaries(cp.trim().split(File.pathSeparator))
        return existing
    }
    val raw=readLibrary(cp)
    val bytes=Encoder().encode(raw,key)
    Files.createDirectories(root)
    val tmp=Files.createTempFile(root,"publish-",".tmp")
    try {
        Files.newOutputStream(tmp).use { it.write(bytes); it.write(sha().digest(bytes)) }
        Files.move(tmp,file,ATOMIC_MOVE,REPLACE_EXISTING)
    } finally { Files.deleteIfExists(tmp) }
    System.err.println("index built $key bytes=${bytes.size+32}")
    return raw
}
