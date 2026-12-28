import java.nio.file.Files
import java.nio.file.Path

private fun identity(d:Def)=listOf(d.home,d.id,d.name,d.kind,d.type,d.params,d.ext,d.vars.toList(),d.restricted,d.origin,d.jvm)

fun main(args:Array<String>) {
    val base=Files.createTempDirectory(Path.of("work"),"index-test-")
    val a=Files.createDirectory(base.resolve("a"))
    val b=Files.createDirectory(base.resolve("b"))
    fun stub(name: String, field: String = "value"): ByteArray {
        val writer = org.jetbrains.org.objectweb.asm.ClassWriter(0)
        writer.visit(61, 1, name, null, "java/lang/Object", null)
        writer.visitField(1, field, "I", null, null).visitEnd()
        writer.visitEnd()
        return writer.toByteArray()
    }
    val file=Files.write(a.resolve("A.class"),stub("A"))
    val timestamp=Files.getLastModifiedTime(file)
    Files.write(b.resolve("B.class"),stub("B"))
    val cp="$a:$b"
    val key=cacheKey(cp,"")
    check(key!=cacheKey("$b:$a",""))
    check(key!=cacheKey(cp,"|different"))
    check(key!=cacheKey(cp,"|-Xplugin=$file"))
    Files.write(file,stub("A","other"))
    Files.setLastModifiedTime(file,timestamp)
    check(key!=cacheKey(cp,""))
    Files.write(file,stub("A"))
    check(key==cacheKey(cp,""))
    Files.write(a.resolve("C.class"),stub("B"))
    check(key!=cacheKey(cp,""))
    Files.delete(a.resolve("C.class"))
    val store=base.resolve("cache")
    val first=cachedLibrary(cp,key,store)
    check(first.canonical("A")=="A" && first.canonical("B")=="B")
    val path=store.resolve("$key.idx")
    val bytes=Files.readAllBytes(path)
    check(readSnapshot(path,cacheKey("$b:$a",""))==null)
    Files.write(path,bytes.copyOf(20))
    check(readSnapshot(path,key)==null)
    bytes[bytes.lastIndex]=bytes.last().inc()
    Files.write(path,bytes)
    check(readSnapshot(path,key)==null)
    cachedLibrary(cp,key,store)
    check(readSnapshot(path,key)!!.canonical("B")=="B")
    println("PASS ordered content, flags, equal-mtime replacement, insertion, deletion, wrong key, truncation and damaged snapshot recovery")
    val pool = ResidentLibraries(capacity = 1, directory = store)
    val old = BuildSnapshot.capture(cp, "")
    val original = pool.acquire(old)
    check(pool.acquire(BuildSnapshot.capture(cp, "")) === original)
    Files.write(file, stub("A", "other"))
    Files.setLastModifiedTime(file, timestamp)
    val changed = BuildSnapshot.capture(cp, "")
    val next = pool.acquire(changed)
    check(next !== original && next.group("A","other").size == 1 && next.group("A","value").isEmpty())
    Files.write(file, stub("A"))
    val restored = pool.acquire(BuildSnapshot.capture(cp, ""))
    check(restored !== original && restored.group("A","value").size == 1 && pool.loads == 3)
    println("PASS resident identity, same-time replacement, changed members, bounded eviction and reload")
    for(mod in args) {
        val rawPath=Files.readString(Path.of("work/$mod.cp"))
        val raw=readLibrary(rawPath)
        val snapshot=cachedLibrary(rawPath,cacheKey(rawPath))
        check(snapshot.loadOwner!=null && snapshot.members.isEmpty())
        check(snapshot.names==raw.names && snapshot.aliases==raw.aliases && snapshot.total==raw.total)
        check(snapshot.classes.keys==raw.classes.keys)
        for ((key,c) in raw.classes) {
            val x=snapshot.get(key)!!
            check(x.params==c.params && x.variance==c.variance && x.parents==c.parents && x.companionName==c.companionName && x.flavor==c.flavor && x.underlying==c.underlying)
        }
        var members=0
        for((owner,groups) in raw.members) for ((name,defs) in groups) {
            val loaded=snapshot.group(owner,name)
            check(defs.map(::identity)==loaded.map(::identity)) { "$owner.$name" }
            members+=loaded.size
        }
        check(members==snapshot.total)
        println("PASS $mod all ${raw.classes.size} classes and $members member definitions identical after reload")
    }
}
