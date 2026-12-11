package com.parlo.core

import java.nio.file.Files
import kotlin.test.*

class LearningTest {
    @Test fun contentIds() {
        assertEquals(11,Starter.lessons.size)
        assertEquals(36,Starter.phrases.size)
        assertEquals(Starter.lessons.size,Starter.lessons.map{it.id}.distinct().size)
        assertEquals(Starter.phrases.size,Starter.phrases.map{it.id}.distinct().size)
    }
    @Test fun search() {
        assertTrue(findPhrases("caffe").any{it.id=="p09"})
        assertTrue(findPhrases("вокзал").any{it.id=="p10"})
        assertTrue(findPhrases("no-result-123").isEmpty())
    }
    @Test fun paths() {
        assertEquals("confirmed",Story.replay(listOf(0,0,0)).last().first.id)
        assertEquals("eleven",Story.replay(listOf(1,0,1)).last().first.id)
        assertEquals("postponed",Story.replay(listOf(0,1,0)).last().first.id)
        assertEquals("hello",Story.replay(listOf(99)).last().first.id)
        assertEquals("cafe-ten",Story.advance("confirmed",0))
        assertEquals("cafe-eleven",Story.advance("eleven",0))
        assertEquals("museum-end",Story.replay(List(9){0}).last().first.id)
        assertEquals("museum-later",Story.replay(listOf(0,1,0,0,1,1)).last().first.id)
        assertTrue(Story.nodes.values.all{n->n.choices.all{it.next in Story.nodes}})
    }
    @Test fun questions() {
        Starter.lessons.flatMap{it.questions}.forEach { q -> assertTrue(q.check(q.correct)); assertFalse(q.check(-1)) }
        Starter.lessons.flatMap{it.writing}.forEach { w -> assertTrue(w.accepted.all(w::check)); assertFalse(w.check("")) }
    }
    @Test fun writingComparison() {
        val word=WritingExercise("23",listOf("ventitré"),"accent")
        assertTrue(word.check(" Ventitré! "))
        assertFalse(word.check("ventitre"))
        assertTrue(WritingExercise("подруга",listOf("un’amica"),"apostrophe").check("Un'amica."))
    }
    @Test fun packIntegrityAndRollback() {
        val bytes="PARLO-PHRASES\t1\n001\tCiao!\tПривет!\tЗнакомство\n".toByteArray()
        val e=PackEntry("sample",1,"phrases","packs/sample.tsv",ContentProtocol.sha256(bytes),bytes.size,"Sample")
        val catalog=("PARLO-CATALOG\t1\n"+ContentProtocol.entryLine(e)+"\n").toByteArray()
        assertEquals(e,ContentProtocol.parseCatalog(catalog).single())
        assertEquals("sample:001",ContentProtocol.parsePhrases(e,bytes).single().id)
        assertFails { ContentProtocol.validate(e.copy(path="packs/../bad.tsv")) }
        assertFails { ContentProtocol.catalogUrl("https://raw.githubusercontent.com.evil.example/catalog.tsv") }
        assertFails { ContentProtocol.catalogUrl("http://raw.githubusercontent.com/u/r/catalog.tsv") }
        val dir=Files.createTempDirectory("parlo-test").toFile()
        try {
            val store=PackStore(dir)
            store.install(e,bytes)
            assertFails { store.install(e.copy(version=2),bytes+0.toByte()) }
            assertEquals(1,store.installed().single().entry.version)
            store.install(e.copy(version=2),bytes)
            assertFails { store.install(e,bytes) }
            assertEquals(2,PackStore(dir).installed().single().entry.version)
            store.remove(e.id)
            assertTrue(store.installed().isEmpty())
        } finally { dir.deleteRecursively() }
    }
}
