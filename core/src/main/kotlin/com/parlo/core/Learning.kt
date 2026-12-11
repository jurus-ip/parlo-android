package com.parlo.core

import java.text.Normalizer
import java.util.Locale

data class Question(val prompt: String, val options: List<String>, val correct: Int, val explanation: String) {
    init { require(options.size >= 2 && correct in options.indices && options.distinct().size == options.size) }
    fun check(index: Int) = index == correct
}
data class Lesson(val id: String, val level: String, val title: String, val subtitle: String, val theory: String, val examples: List<Pair<String,String>>, val questions: List<Question>, val writing: List<WritingExercise> = emptyList())
data class Phrase(val id: String, val it: String, val ru: String, val context: String)
object Starter {
    // Original demonstration examples; not a transcription of the uploaded phrasebooks.
    val lessons = listOf(
        Lesson("pre-01", "Pre-A1", "Звуки и приветствия", "Ciao, buongiorno", "Перед e и i буква c обычно произносится как [tʃ], перед a, o, u — как [k]. В сочетаниях che, chi буква h сохраняет звук [k]. Ciao подходит для неформального общения; buongiorno — нейтральное вежливое приветствие.", listOf("Ciao!" to "Привет! / Пока!", "Buongiorno!" to "Добрый день!", "Come stai?" to "Как ты?", "Chi?" to "Кто?"), listOf(Question("Как поприветствовать незнакомого человека днём?",listOf("Buongiorno!","Arrivederci!","Grazie!"),0,"Buongiorno — нейтральное вежливое приветствие."), Question("Какое сочетание сохраняет звук [k] перед i?",listOf("ci","chi","gi"),1,"В chi буква h сохраняет звук [k]."))),
        Lesson("a1-01", "A1", "Глагол essere", "Быть и представляться", "Essere — неправильный глагол: io sono, tu sei, lui/lei è, noi siamo, voi siete, loro sono. В итальянском подлежащее часто опускается, если его можно понять по форме глагола и контексту. Для вежливого обращения Lei используется форма третьего лица единственного числа.",listOf("Sono russo." to "Я русский.","Sei italiano?" to "Ты итальянец?","Siamo amici." to "Мы друзья.","Lei è italiana?" to "Вы итальянка?"),listOf(Question("Мы друзья.",listOf("Siamo amici.","Sono amici.","Siete amici."),0,"Siamo — форма первого лица множественного числа."),Question("Вы итальянец? (вежливо)",listOf("Sei italiano?","Lei è italiano?","Siete italiano?"),1,"Вежливое Lei требует третьего лица единственного числа: è."))),
        Lesson("a1-02", "A1", "Глагол avere", "Возраст и обладание", "Avere — иметь: io ho, tu hai, lui/lei ha, noi abbiamo, voi avete, loro hanno. Возраст по-итальянски выражается с avere: Ho vent'anni. Голод и жажда тоже часто выражаются с avere: avere fame, avere sete. Буква h в этих формах не произносится.",listOf("Ho fame." to "Я голоден.","Hai sete?" to "Ты хочешь пить?","Abbiamo tempo." to "У нас есть время.","Ho vent'anni." to "Мне двадцать лет."),listOf(Question("Мне двадцать лет.",listOf("Sono vent'anni.","Ho vent'anni.","Hai vent'anni."),1,"Для возраста используется avere, здесь ho."),Question("У нас есть время.",listOf("Hanno tempo.","Avete tempo.","Abbiamo tempo."),2,"Abbiamo — форма первого лица множественного числа.")))
    ) + MoreStarter.lessons
    val phrases = listOf(
        Phrase("p01","Ciao!","Привет! / Пока!","Неформальное общение"),Phrase("p02","Buongiorno!","Добрый день!","Вежливое приветствие"),Phrase("p03","Come stai?","Как ты?","Знакомство"),Phrase("p04","Mi chiamo Marco.","Меня зовут Марко.","Знакомство"),Phrase("p05","Piacere!","Приятно познакомиться!","Знакомство"),Phrase("p06","Grazie mille.","Большое спасибо.","Речевой этикет"),Phrase("p07","Non capisco.","Я не понимаю.","Уточнение"),Phrase("p08","Può ripetere, per favore?","Не могли бы Вы повторить?","Вежливая просьба"),Phrase("p09","Vorrei un caffè.","Я хотел бы кофе.","Кафе"),Phrase("p10","Dov'è la stazione?","Где вокзал?","Город"),Phrase("p11","Quanto costa?","Сколько это стоит?","Покупки"),Phrase("p12","A domani!","До завтра!","Прощание")) + MoreStarter.phrases
}
fun normalize(value: String): String = Normalizer.normalize(value.lowercase(Locale.ROOT),Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace('’','\'').trim()
fun findPhrases(query: String, phrases: List<Phrase> = Starter.phrases): List<Phrase> {
    val q = normalize(query)
    return phrases.filter { p -> listOf(p.it,p.ru,p.context).any { normalize(it).contains(q) } }
}

data class Choice(val text: String, val next: String, val ru: String)
data class Node(val id: String, val it: String, val ru: String, val choices: List<Choice> = emptyList(), val speaker: String = "Marco", val chapter: Int = 1)
object Story {
    const val start = "hello"
    val nodes = listOf(
        Node("hello","Ciao! Sono Marco. Piacere di conoscerti!","Привет! Я Марко. Приятно познакомиться!",listOf(Choice("Ciao! Piacere!","invite","Привет! Приятно познакомиться!"),Choice("Buongiorno! Piacere.","invite","Добрый день! Приятно познакомиться."))),
        Node("invite","Ti va di prendere un caffè domani?","Хочешь выпить кофе завтра?",listOf(Choice("Sì, volentieri!","time","Да, с удовольствием!"),Choice("Mi dispiace, domani non posso.","later","Извини, завтра не могу."))),
        Node("time","Perfetto! Alle dieci?","Отлично! В десять?",listOf(Choice("Va bene. A domani!","confirmed","Хорошо. До завтра!"),Choice("Possiamo vederci alle undici?","eleven","Можем встретиться в одиннадцать?"))),
        Node("later","Nessun problema! Ci sentiamo domani?","Без проблем! Созвонимся завтра?",listOf(Choice("Sì, a domani!","postponed","Да, до завтра!"))),
        Node("confirmed","A domani! Ci vediamo al bar alle dieci.","До завтра! Встретимся в кафе в десять.",listOf(Choice("A domani, Marco!","cafe-ten","До завтра, Марко!"))),
        Node("eleven","Certo! Alle undici, allora. A domani!","Конечно! Тогда в одиннадцать. До завтра!",listOf(Choice("Grazie, a domani!","cafe-eleven","Спасибо, до завтра!"))),
        Node("postponed","A domani! Buona giornata.","До завтра! Хорошего дня.",listOf(Choice("Anche a te!","next-day","И тебе!"))),
        Node("next-day","Buongiorno! Oggi hai un po' di tempo?","Доброе утро! Сегодня у тебя есть немного времени?",listOf(Choice("Sì, oggi ho tempo.","cafe-later","Да, сегодня у меня есть время."),Choice("No, mi dispiace.","museum-invite","Нет, извини.")),chapter=2),
        Node("cafe-ten","Buongiorno! Sono al bar. Sono le dieci. Sei qui?","Доброе утро! Я в кафе. Сейчас десять. Ты здесь?",listOf(Choice("Sì, sono qui!","coffee","Да, я здесь!"),Choice("Scusa, arrivo tra poco.","coffee","Извини, скоро буду.")),chapter=2),
        Node("cafe-eleven","Ciao! Sono al bar. Sono le undici. Sei qui?","Привет! Я в кафе. Сейчас одиннадцать. Ты здесь?",listOf(Choice("Sì, sono qui!","coffee","Да, я здесь!"),Choice("Scusa, arrivo tra poco.","coffee","Извини, скоро буду.")),chapter=2),
        Node("cafe-later","Bene! Ci vediamo al bar vicino alla stazione?","Хорошо! Встретимся в кафе возле вокзала?",listOf(Choice("Va bene!","coffee","Хорошо!")),chapter=2),
        Node("coffee","Ecco Giulia, una mia amica. Giulia, ti presento il mio nuovo amico.","Вот Джулия, моя подруга. Джулия, познакомься с моим новым другом.",listOf(Choice("Ciao, Giulia! Piacere.","giulia","Привет, Джулия! Приятно познакомиться.")),chapter=2),
        Node("giulia","Piacere! Ti piace Roma?","Приятно познакомиться! Тебе нравится Рим?",listOf(Choice("Sì, mi piace molto.","museum-invite","Да, очень нравится."),Choice("Non conosco ancora bene la città.","museum-invite","Я ещё плохо знаю город.")),speaker="Giulia",chapter=2),
        Node("museum-invite","C'è una mostra interessante sabato. Ti va di venire?","В субботу есть интересная выставка. Хочешь пойти?",listOf(Choice("Volentieri! Dov'è?","museum-address","С удовольствием! Где она?"),Choice("Sabato non posso.","museum-later","В субботу не могу.")),speaker="Marco",chapter=2),
        Node("museum-address","È in centro, vicino a Piazza Venezia. Ti mando l'indirizzo.","Она в центре, рядом с площадью Венеции. Пришлю тебе адрес.",listOf(Choice("Grazie mille!","museum-end","Большое спасибо!")),chapter=2),
        Node("museum-later","Nessun problema. Un'altra volta!","Без проблем. В другой раз!",chapter=2),
        Node("museum-end","Prego! Ci sentiamo venerdì per l'orario.","Пожалуйста! Спишемся в пятницу, чтобы договориться о времени.",chapter=2)
    ).associateBy { it.id }
    fun advance(id: String, index: Int): String? = nodes[id]?.choices?.getOrNull(index)?.next
    fun replay(indices: List<Int>): List<Pair<Node, Choice?>> {
        val out = mutableListOf<Pair<Node,Choice?>>()
        var node = nodes.getValue(start)
        for (i in indices) {
            val choice = node.choices.getOrNull(i) ?: break
            out.add(node to choice)
            node = nodes.getValue(choice.next)
        }
        out.add(node to null)
        return out
    }
}
