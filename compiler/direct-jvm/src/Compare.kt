import java.io.File
import org.jetbrains.kotlin.parsing.DirectParser

fun main(args:Array<String>)=environment {
    val parser=DirectParser()
    for (m in args) {
        var count=0
        var nodes=0
        var bad=0
        var spans=0
        for (f in File(File("work/$m.root").readText().trim()).walkTopDown().filter { it.extension=="kt" }) {
            val a=readTree(f.path)
            val b=try { Tree(f.path,a.text,parser) } catch (e:Throwable) {
                println("parse ${f.name} "+e.toString())
                if (bad++<1) e.printStackTrace()
                continue
            }
            count++
            nodes+=a.size
            if (a.size!=b.size) bad++
            for (i in 0 until a.size) {
                if (a.size!=b.size && i>=b.size || a.kind[i]!=b.kind[i] || a.up[i]!=b.up[i] || a.after[i]!=b.after[i]) {
                    val k=(i until minOf(a.size,b.size)).firstOrNull { a.kind[it]!=b.kind[it] || a.up[it]!=b.up[it] } ?: i
                    println("struct ${f.name} ${a.size} vs ${b.size} $k "+a.kind[k]+" "+b.kind.getOrNull(k)+" "+a.raw(k).take(43).replace('\n',' '))
                    bad++
                    break
                }
                if (a.begin[i]!=b.begin[i] || a.end[i]!=b.end[i]) {
                    if(spans++<15) println("span ${f.name} ${a.kind[i]} ${a.begin[i]}-${a.end[i]} ${b.begin[i]}-${b.end[i]} "+a.raw(i).take(55).replace('\n',' '))
                }
            }
        }
        println("$m files=$count nodes=$nodes bad=$bad spans=$spans")
        check(bad==0 && spans==0 && count>0)
    }
}
