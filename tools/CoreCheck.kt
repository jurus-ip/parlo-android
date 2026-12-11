import com.parlo.core.*
import java.io.File
import java.nio.file.Files

fun main() {
    var count=0
    fun expect(ok:Boolean){check(ok){"Failed assertion ${count+1}"};count++}
    fun rejected(action:()->Unit){expect(runCatching(action).isFailure)}
    expect(Starter.lessons.size==11)
    expect(Starter.phrases.size==36)
    expect(Starter.lessons.map{it.id}.distinct().size==Starter.lessons.size)
    expect(Starter.phrases.map{it.id}.distinct().size==Starter.phrases.size)
    expect(findPhrases("caffe").any{it.id=="p09"})
    expect(findPhrases("ВОКЗАЛ").any{it.id=="p10"})
    expect(findPhrases("ничего123").isEmpty())
    expect(findPhrases("").size==36)
    expect(Story.nodes.values.all{n->n.choices.all{it.next in Story.nodes}})
    expect(Story.replay(listOf(0,0,0)).last().first.id=="confirmed")
    expect(Story.replay(listOf(1,0,1)).last().first.id=="eleven")
    expect(Story.replay(listOf(0,1,0)).last().first.id=="postponed")
    expect(Story.replay(listOf(99)).last().first.id=="hello")
    expect(Story.advance("confirmed",0)=="cafe-ten")
    expect(Story.advance("eleven",0)=="cafe-eleven")
    expect(Story.replay(listOf(0,0,0,0,0,0,0,0,0)).last().first.id=="museum-end")
    expect(Story.replay(listOf(0,1,0,0,1,1)).last().first.id=="museum-later")
    expect(Story.nodes["giulia"]?.speaker=="Giulia")
    expect(Story.advance("museum-end",0)==null)
    expect(Starter.lessons.flatMap{it.questions}.size==30)
    expect(Starter.lessons.flatMap{it.questions}.all{q->q.check(q.correct)&&!q.check(-1)})
    expect(Starter.lessons.flatMap{it.writing}.size==16)
    expect(Starter.lessons.flatMap{it.writing}.all{w->w.accepted.all(w::check)&&!w.check("")})
    val writing=WritingExercise("23",listOf("ventitré"),"accent")
    expect(writing.check(" Ventitré! "))
    expect(!writing.check("ventitre"))
    expect(WritingExercise("подруга",listOf("un’amica"),"apostrophe").check("Un'amica."))
    val catalog=File("content/catalog.tsv").readBytes()
    val entries=ContentProtocol.parseCatalog(catalog)
    expect(entries.size==1)
    val e=entries.single();val data=File("content",e.path).readBytes()
    expect(ContentProtocol.parsePhrases(e,data).size==30)
    expect(ContentProtocol.parsePhrases(e,data).all{it.id.startsWith("${e.id}:")})
    expect(ContentProtocol.packUrl(ContentProtocol.catalogUrl("https://raw.githubusercontent.com/user/repo/main/content/catalog.tsv"),e).toString()=="https://raw.githubusercontent.com/user/repo/main/content/${e.path}")
    rejected{ContentProtocol.catalogUrl("http://raw.githubusercontent.com/u/r/catalog.tsv")}
    rejected{ContentProtocol.catalogUrl("https://raw.githubusercontent.com.evil.example/catalog.tsv")}
    rejected{ContentProtocol.catalogUrl("https://evil.example/catalog.tsv")}
    rejected{ContentProtocol.catalogUrl("https://raw.githubusercontent.com/u/r/catalog.tsv?token=secret")}
    rejected{ContentProtocol.validate(e.copy(path="packs/../outside.tsv"))}
    rejected{ContentProtocol.validate(e.copy(id="../x"))}
    rejected{ContentProtocol.parseCatalog(catalog+ (ContentProtocol.entryLine(e)+"\n").toByteArray())}
    rejected{ContentProtocol.parsePhrases(e,data+0.toByte())}
    val corrupt=data.copyOf().apply{this[lastIndex]=0}
    rejected{ContentProtocol.parsePhrases(e,corrupt)}
    val dir=Files.createTempDirectory("parlo-check").toFile()
    try{
        val store=PackStore(dir)
        expect(store.installed().isEmpty())
        expect(store.install(e,data).phrases.size==30)
        expect(PackStore(dir).installed().single().entry==e)
        rejected{store.install(e.copy(version=2),corrupt)}
        expect(store.installed().single().entry.version==1)
        store.install(e.copy(version=2),data)
        expect(store.installed().single().entry.version==2)
        rejected{store.install(e,data)}
        val changedData=data+"\n".toByteArray()
        rejected{store.install(e.copy(version=2,sha256=ContentProtocol.sha256(changedData),bytes=changedData.size),changedData)}
        expect(store.installed().single().entry.version==2)
        store.remove(e.id)
        expect(store.installed().isEmpty())
    }finally{dir.deleteRecursively()}
    println("PASS: $count assertions — content IDs, search, dialogue branches, writing, catalog validation, integrity and safe update")
}
