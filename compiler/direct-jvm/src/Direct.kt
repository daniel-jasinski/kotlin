package org.jetbrains.kotlin.parsing

import Tree
import org.jetbrains.kotlin.com.intellij.lang.*
import org.jetbrains.kotlin.com.intellij.openapi.project.Project
import org.jetbrains.kotlin.com.intellij.openapi.util.UserDataHolderBase
import org.jetbrains.kotlin.com.intellij.psi.tree.IElementType
import org.jetbrains.kotlin.com.intellij.psi.tree.TokenSet
import org.jetbrains.kotlin.lexer.KotlinLexer
import org.jetbrains.kotlin.lexer.KtTokens.*

/** Receives the nodes of one file in source order. [open] and [close] nest. */
interface SyntaxSink {
    fun begin(capacity: Int)
    fun token(type: IElementType, start: Int, end: Int)
    fun open(type: IElementType, start: Int, end: Int)
    fun close()
}

/** Per-worker input cursor. KotlinParsing supplies the grammar including expression precedence. */
class DirectParser : UserDataHolderBase(), SemanticWhitespaceAwarePsiBuilder {
    private val lexer = KotlinLexer()
    private lateinit var text: String
    private var count = 0
    private var pos = 0
    private var tokens = arrayOfNulls<IElementType>(2048)
    /** What starts at each token when signs such as `?.` count as one. */
    private var whole = arrayOfNulls<IElementType>(2048)
    private var offsets = IntArray(2048)
    private var lines = BooleanArray(2048)
    private var trivia = BooleanArray(2048)
    private val labels = arrayOfNulls<String>(2048)
    private fun label(token: IElementType): String {
        val slot = token.index.toInt()
        if (slot !in labels.indices) return token.toString()
        return labels[slot] ?: token.toString().also { labels[slot] = it }
    }
    private val newlines = Switch()
    private val joins = Switch()
    private var textAt = -1
    private var textHere = ""

    /** A setting that the grammar changes for a while and then takes back. */
    private class Switch {
        @JvmField var on = true
        private var before = BooleanArray(64)
        private var depth = 0
        fun reset() { on = true; depth = 0 }
        fun set(value: Boolean) {
            if (depth == before.size) before = before.copyOf(depth * 2)
            before[depth++] = on
            on = value
        }
        fun restore() { on = before[--depth] }
    }
    private var lastDone: Mark? = null

    // Events 2*i and 2*i+1 open and close a production. Precede inserts an
    // opening event before the left operand, without moving that subtree.
    private val marks = ArrayList<Mark>()
    private var used = 0
    private var tail = 0
    private var next = IntArray(4096)
    private var prev = IntArray(4096)

    fun parse(tree: Tree) {
        read(tree.text)
        write(tree)
    }

    /** Parses [source] into [sink], without the string kinds of a [Tree]. */
    fun parse(source: String, sink: SyntaxSink) {
        read(source)
        write(sink)
    }

    private fun read(source: String) {
        text=source
        used=1
        tail=0
        next[0]=0
        if(marks.isEmpty()) marks.add(Mark(0))
        lastDone=null
        newlines.reset()
        joins.reset()
        textAt = -1
        count=0
        var sawLine=false
        lexer.start(text)
        while(true) {
            if(count+1>=offsets.size) {
                val n=offsets.size*2
                tokens=tokens.copyOf(n)
                whole=whole.copyOf(n)
                offsets=offsets.copyOf(n)
                lines=lines.copyOf(n)
                trivia=trivia.copyOf(n)
            }
            val type=lexer.tokenType ?: break
            offsets[count]=lexer.tokenStart
            tokens[count]=type
            trivia[count] = type == WHITE_SPACE || COMMENTS.contains(type)
            if (type==WHITE_SPACE) {
                for (i in lexer.tokenStart until lexer.tokenEnd) if(text[i]=='\n') sawLine=true
            } else if (!trivia[count]) {
                lines[count]=sawLine
                sawLine=false
            }
            count++
            lexer.advance()
        }
        offsets[count]=text.length
        tokens[count]=null
        lines[count]=true
        for (i in 0..count) whole[i] = joined(i)
        pos=skip(0)
        KotlinParsing.createForTopLevelNonLazy(this).parseFile()
        check(eof())
    }

    private fun skip(start:Int):Int {
        var i=start
        while(i<count && trivia[i]) i++
        return i
    }
    private fun boundary(i:Int):Int {
        var j=i
        while(j>0 && trivia[j-1]) j--
        return j
    }
    private fun write(tree:Tree) {
        var event=next[0]
        var cursor=skip(0)
        var parent=-1
        tree.reserve(count+used)
        while(event!=0) {
            val m=marks[event shr 1]
            val opening=event and 1==0
            val limit=if(opening) m.first else m.limit
            while(cursor<limit) {
                tree.add(label(tokens[cursor]!!),offsets[cursor],offsets[cursor+1],parent)
                cursor=skip(cursor+1)
            }
            if(opening) {
                require(m.issue==null) { "${m.issue} at ${m.startOffset} ${text.substring(maxOf(0,m.startOffset-18),minOf(text.length,m.startOffset+15))}" }
                parent=tree.add(label(m.type!!),m.startOffset,m.endOffset,parent)
                if(m.collapsed) cursor=m.limit
            } else {
                tree.after[parent]=tree.size
                parent=tree.up[parent]
            }
            event=next[event]
        }
        check(parent<0 && cursor==count)
    }
    private fun write(sink: SyntaxSink) {
        var event = next[0]
        var cursor = skip(0)
        sink.begin(count + used)
        while (event != 0) {
            val m = marks[event shr 1]
            val opening = event and 1 == 0
            val limit = if (opening) m.first else m.limit
            while (cursor < limit) {
                sink.token(tokens[cursor]!!, offsets[cursor], offsets[cursor + 1])
                cursor = skip(cursor + 1)
            }
            if (opening) {
                require(m.issue == null) { "${m.issue} at ${m.startOffset}" }
                sink.open(m.type!!, m.startOffset, m.endOffset)
                if (m.collapsed) cursor = m.limit
            } else sink.close()
            event = next[event]
        }
    }
    private fun link(before:Int, id:Int) {
        val after=next[before]
        prev[id]=before
        next[id]=after
        next[before]=id
        if(after==0) tail=id else prev[after]=id
    }
    private fun open(at:Int,before:Int):Mark {
        if(2*used+1>=next.size) {
            next=next.copyOf(next.size*2)
            prev=prev.copyOf(prev.size*2)
        }
        if(used==marks.size) marks.add(Mark(used))
        val m=marks[used++]
        m.first=at
        m.limit=at
        m.type=null
        m.left=null
        m.right=null
        m.collapsed=false
        m.issue=null
        link(before,m.id)
        return m
    }
    private fun bind(at:Int,binder:WhitespacesAndCommentsBinder?,left:Boolean):Int {
        val start=boundary(at)
        if(start==at || binder==null) return if(left) at else start
        val part=object : AbstractList<IElementType>() {
            override val size get()=at-start
            override fun get(index:Int)=tokens[start+index]!!
        }
        return start+binder.getEdgePosition(part,start==0 || at==count) {
            text.substring(offsets[start+it],offsets[start+it+1])
        }
    }

    private inner class Mark(slot:Int) : PsiBuilder.Marker {
        val id=slot*2
        var first=0
        var limit=0
        var type:IElementType?=null
        var collapsed=false
        var issue:String?=null
        var left:WhitespacesAndCommentsBinder?=null
        var right:WhitespacesAndCommentsBinder?=null
        override fun getTokenType()=type
        override fun getStartOffset()=if(id==2) 0 else offsets[bind(first,left,true)]
        override fun getEndOffset()=when {
            id==2 -> text.length
            // Empty lambda bodies can still own comments through the grammar’s edge binders.
            limit==first -> maxOf(startOffset, offsets[bind(limit, right, false)])
            else -> offsets[bind(limit,right,false)]
        }
        override fun precede():PsiBuilder.Marker=open(first,prev[id])
        override fun rollbackTo() {
            pos=first
            tail=prev[id]
            next[tail]=0
            lastDone=if(tail and 1==1) marks[tail shr 1] else null
        }
        override fun drop() {
            val before=prev[id]
            val after=next[id]
            next[before]=after
            if(after==0) tail=before else prev[after]=before
        }
        override fun done(type:IElementType) {
            this.type=type
            limit=pos
            lastDone=this
            link(tail,id+1)
        }
        override fun collapse(type:IElementType) {
            tail=id
            next[tail]=0
            collapsed=true
            done(type)
        }
        override fun setCustomEdgeTokenBinders(l:WhitespacesAndCommentsBinder?,r:WhitespacesAndCommentsBinder?) {
            left=l
            right=r
        }
        override fun error(message:String) { issue=message; done(org.jetbrains.kotlin.com.intellij.psi.TokenType.ERROR_ELEMENT) }
    }
    override fun mark():PsiBuilder.Marker=open(pos,tail)
    override fun getLatestDoneMarker(): LighterASTNode? = lastDone
    override fun getOriginalText()=text
    override fun getCurrentOffset()=offsets[pos]
    override fun rawTokenIndex()=pos
    override fun rawTokenTypeStart(steps:Int):Int {
        val i=pos+steps
        return if(i<0) -1 else offsets[minOf(i,count)]
    }
    override fun rawLookup(steps:Int):IElementType? {
        val i=pos+steps
        return if(i in 0 until count) tokens[i] else null
    }
    override fun eof()=pos>=count
    override fun remapCurrentToken(type:IElementType) {
        tokens[pos]=type
        whole[pos]=joined(pos)
        if (pos>0) whole[pos-1]=joined(pos-1)
    }
    override fun isWhitespaceOrComment(type:IElementType)=WHITE_SPACE_OR_COMMENT_BIT_SET.contains(type)
    override fun newlineBeforeCurrentToken()=newlines.on && lines[pos]
    override fun disableNewlines() { newlines.set(false) }
    override fun enableNewlines() { newlines.set(true) }
    override fun restoreNewlinesState() { newlines.restore() }
    override fun disableJoiningComplexTokens() { joins.set(false) }
    override fun enableJoiningComplexTokens() { joins.set(true) }
    override fun restoreJoiningComplexTokensState() { joins.restore() }
    private fun joined(i:Int):IElementType? {
        return when(val a=tokens[i]) {
            QUEST -> when(tokens[i+1]) { DOT -> SAFE_ACCESS; COLON -> ELVIS; else -> a }
            EXCL -> if(tokens[i+1]==EXCL) EXCLEXCL else a
            OR -> if(tokens[i+1]==DOT) ERROR_SAFE_ACCESS else a
            else -> a
        }
    }
    private fun at(i:Int):IElementType? = if(joins.on) whole[i] else tokens[i]
    override fun getTokenType()=at(pos)
    override fun lookAhead(steps:Int):IElementType? {
        var i=pos
        repeat(steps) {
            if(i>=count) return null
            i=skip(i+if(at(i)===tokens[i]) 1 else 2)
        }
        return at(i)
    }
    override fun getTokenText():String? {
        if(eof()) return null
        if (textAt == pos) return textHere
        val long = at(pos)!==tokens[pos]
        val here = text.substring(offsets[pos],offsets[pos+if(long) 2 else 1])
        if (!long) { textAt = pos; textHere = here }
        return here
    }
    override fun advanceLexer() {
        val type=at(pos) ?: return
        if(type===tokens[pos]) pos=skip(pos+1)
        else {
            val m=mark()
            pos=skip(pos+2)
            m.collapse(type)
        }
    }
    override fun error(message:String) { mark().error(message) }
    override fun getProject():Project?=null
    override fun getTreeBuilt():ASTNode=kotlin.error("AST requested")
    override fun getLightTree():Nothing=kotlin.error("LightTree requested")
    override fun setTokenTypeRemapper(remapper:ITokenTypeRemapper?)=error("Token remapper")
    override fun setWhitespaceSkippedCallback(callback:WhitespaceSkippedCallback?)=error("Whitespace callback")
    override fun setDebugMode(debugMode:Boolean) {}
    override fun enforceCommentTokens(tokens:TokenSet)=error("Comment tokens")
}
