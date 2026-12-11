package com.parlo.app

import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parlo.core.*
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private val ttsReady = mutableStateOf(false)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                ttsReady.value = engine != null && engine.setLanguage(Locale.ITALY) >= TextToSpeech.LANG_AVAILABLE
            }
        }
        val repository = ContentRepository(filesDir)
        val prefs = getSharedPreferences("parlo_settings", MODE_PRIVATE)
        setContent {
            var theme by rememberSaveable { mutableStateOf(prefs.getString("theme", "system") ?: "system") }
            var completed by remember { mutableStateOf(prefs.getStringSet("completed", emptySet())?.toSet() ?: emptySet()) }
            var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()) }
            var history by remember { mutableStateOf(prefs.getString("story", "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }) }
            var speechError by remember { mutableStateOf(false) }
            ParloTheme(theme) {
                ParloApp(repository, theme, { theme=it; prefs.edit().putString("theme",it).apply() }, completed, { id -> completed=completed+id; prefs.edit().putStringSet("completed",completed).apply() }, favorites, { id -> favorites=if(id in favorites) favorites-id else favorites+id; prefs.edit().putStringSet("favorites",favorites).apply() }, history, { h -> history=h; prefs.edit().putString("story",h.joinToString(",")).apply() }, ttsReady.value, { s -> if(tts?.speak(s,TextToSpeech.QUEUE_FLUSH,null,"parlo-${System.nanoTime()}") != TextToSpeech.SUCCESS) speechError=true })
                if(speechError) AlertDialog(onDismissRequest={speechError=false},title={Text("Озвучивание недоступно")},text={Text("Проверь установленный итальянский голос в системных настройках синтеза речи.")},confirmButton={TextButton(onClick={speechError=false}){Text("Понятно")}})
            }
        }
    }
    override fun onDestroy() { tts?.stop(); tts?.shutdown(); super.onDestroy() }
}
private val Light=lightColorScheme(primary=Color(0xFF345846),onPrimary=Color.White,background=Color(0xFFF5F2EA),onBackground=Color(0xFF263B31),surface=Color(0xFFFFFCF6),onSurface=Color(0xFF263B31),surfaceVariant=Color(0xFFE7E9DF),onSurfaceVariant=Color(0xFF56665C),outline=Color(0xFFA8B1A2),secondary=Color(0xFF786344))
private val Dark=darkColorScheme(primary=Color(0xFFB2C9B0),onPrimary=Color(0xFF20352A),background=Color(0xFF171D1A),onBackground=Color(0xFFF0EDE3),surface=Color(0xFF202823),onSurface=Color(0xFFF0EDE3),surfaceVariant=Color(0xFF303A32),onSurfaceVariant=Color(0xFFB5C2B3),outline=Color(0xFF718174),secondary=Color(0xFFD8C19A))
@Composable private fun ParloTheme(mode:String,content:@Composable ()->Unit){
    val dark=when(mode){"dark"->true;"light"->false;else->androidx.compose.foundation.isSystemInDarkTheme()}
    MaterialTheme(colorScheme=if(dark) Dark else Light,content=content)
}
private enum class Tab(val title:String,val icon:String){HOME("Главная","home"),ACADEMY("Академия","academy"),LIFE("Жизнь","life"),VOICE("Голос","voice"),LIBRARY("Словарь","library")}
@Composable private fun ParloApp(repository:ContentRepository,theme:String,onTheme:(String)->Unit,completed:Set<String>,finish:(String)->Unit,favorites:Set<String>,toggle:(String)->Unit,history:List<Int>,onHistory:(List<Int>)->Unit,ttsReady:Boolean,speak:(String)->Unit){
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var activeLesson by rememberSaveable { mutableStateOf<String?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var contentScreen by rememberSaveable { mutableStateOf(false) }
    var installed by remember { mutableStateOf(emptyList<InstalledPack>()) }
    LaunchedEffect(contentScreen) { installed=withContext(Dispatchers.IO){repository.installed()} }
    val lesson=Starter.lessons.find{it.id==activeLesson}
    BackHandler(enabled=contentScreen || settings || lesson!=null || tab!=Tab.HOME){ when { contentScreen->contentScreen=false; settings->settings=false; lesson!=null->activeLesson=null; else->tab=Tab.HOME } }
    Scaffold(containerColor=MaterialTheme.colorScheme.background,topBar={
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal=20.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
            if(contentScreen || settings || lesson!=null) IconButton(onClick={if(contentScreen)contentScreen=false else if(settings)settings=false else activeLesson=null}){Icon(Icons.Default.ArrowBack,"Назад")}
            Text("P A R L O",fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary,fontSize=15.sp,modifier=Modifier.weight(1f))
            IconButton(onClick={settings=!settings; contentScreen=false; activeLesson=null}){Icon(Icons.Default.Settings,"Настройки")}
        }
    },bottomBar={if(!contentScreen && !settings && lesson==null) NavigationBar(containerColor=MaterialTheme.colorScheme.surface){
        Tab.entries.forEach{ t->NavigationBarItem(selected=tab==t,onClick={tab=t},icon={Icon(when(t){Tab.HOME->Icons.Default.Home;Tab.ACADEMY->Icons.Default.Info;Tab.LIFE->Icons.Default.Email;Tab.VOICE->Icons.Default.PlayArrow;Tab.LIBRARY->Icons.Default.Search},null)},label={Text(t.title,fontSize=10.sp,maxLines=1)})}
    }}){ padding ->
        Box(Modifier.fillMaxSize().padding(padding)){
            when {
                contentScreen -> ContentScreen(repository,installed){installed=it}
                settings -> Settings(theme,onTheme)
                lesson!=null -> LessonScreen(lesson,ttsReady,speak,onFinish={finish(lesson.id);activeLesson=null})
                tab==Tab.HOME -> Home(completed,history,{activeLesson=it},{tab=it})
                tab==Tab.ACADEMY -> Academy(completed){activeLesson=it}
                tab==Tab.LIFE -> Messenger(history,onHistory,ttsReady,speak)
                tab==Tab.VOICE -> Voice(ttsReady,speak)
                tab==Tab.LIBRARY -> Library(favorites,toggle,ttsReady,speak,installed.flatMap{it.phrases}){contentScreen=true}
            }
        }
    }
}
@Composable private fun Heading(title:String,subtitle:String){
    Text(title,fontFamily=FontFamily.Serif,fontSize=33.sp,lineHeight=39.sp,color=MaterialTheme.colorScheme.onBackground)
    Spacer(Modifier.height(5.dp)); Text(subtitle,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
@Composable private fun Panel(content:@Composable ColumnScope.()->Unit){
    Surface(shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(9.dp),content=content)
    }
}
@Composable private fun Page(state:LazyListState=rememberLazyListState(),content:LazyListScopeWrapper.()->Unit){
    LazyColumn(Modifier.fillMaxSize(),state=state,contentPadding=PaddingValues(start=20.dp,end=20.dp,top=10.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        LazyListScopeWrapper(this).content()
    }
}
private class LazyListScopeWrapper(private val scope:androidx.compose.foundation.lazy.LazyListScope){
    fun block(key:String?=null,content:@Composable ()->Unit){ scope.item(key=key){content()} }
}
@Composable private fun Home(completed:Set<String>,history:List<Int>,open:(String)->Unit,go:(Tab)->Unit){
    val next=Starter.lessons.firstOrNull{it.id !in completed} ?: Starter.lessons.first()
    Page {
        block { Heading("Buongiorno.","Un passo alla volta. — Шаг за шагом.") }
        block { Surface(color=MaterialTheme.colorScheme.primary,shape=RoundedCornerShape(24.dp)){
            Column(Modifier.fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                Text("ТВОЙ ПУТЬ  /  ${next.level}",color=MaterialTheme.colorScheme.onPrimary,fontSize=11.sp,fontWeight=FontWeight.Bold)
                Text(next.title,color=MaterialTheme.colorScheme.onPrimary,fontFamily=FontFamily.Serif,fontSize=27.sp)
                Text("Пройдено ${completed.size} из ${Starter.lessons.size} стартовых занятий",color=MaterialTheme.colorScheme.onPrimary,fontSize=13.sp)
                LinearProgressIndicator(progress={completed.size.toFloat()/Starter.lessons.size},modifier=Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.onPrimary,trackColor=MaterialTheme.colorScheme.onPrimary.copy(alpha=.2f))
                FilledTonalButton(onClick={open(next.id)},modifier=Modifier.fillMaxWidth()){Text(if(completed.size==Starter.lessons.size)"Повторить занятие" else "Продолжить")}
            }
        } }
        block { Panel{Text("La vita a Roma",fontFamily=FontFamily.Serif,fontSize=25.sp);Text("Marco · ${if(history.isEmpty())"Первое знакомство" else "Продолжение истории"}");Button(onClick={go(Tab.LIFE)},modifier=Modifier.fillMaxWidth()){Text("Открыть переписку")}} }
        block { Panel{Text("Свободная практика",fontWeight=FontWeight.SemiBold);TextButton(onClick={go(Tab.VOICE)}){Text("Итальянский на слух")};HorizontalDivider();TextButton(onClick={go(Tab.LIBRARY)}){Text("Разговорник и избранное")}} }
        block { Text("Версия 0.2 · Стартовые материалы, не полный курс A1",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
@Composable private fun Academy(completed:Set<String>,open:(String)->Unit){Page{
    block{Heading("Accademia","Понимать язык, а не угадывать ответы.")}
    Starter.lessons.forEach{ l->block(l.id){Panel{Text(l.level,color=MaterialTheme.colorScheme.secondary,style=MaterialTheme.typography.labelMedium);Text(l.title,fontSize=23.sp,fontFamily=FontFamily.Serif);Text(l.subtitle);OutlinedButton(onClick={open(l.id)},modifier=Modifier.fillMaxWidth()){Text(if(l.id in completed)"Повторить" else "Открыть урок")}}}}
    block{Text("Стартовая программа: ${Starter.lessons.size} занятий. Полный курс A1 ещё готовится.",color=MaterialTheme.colorScheme.onSurfaceVariant)}
}}
@Composable private fun LessonScreen(l:Lesson,ttsReady:Boolean,speak:(String)->Unit,onFinish:()->Unit){
    var q by rememberSaveable(l.id){mutableIntStateOf(0)}
    var answer by rememberSaveable(l.id){mutableIntStateOf(-1)}
    var written by rememberSaveable(l.id){mutableStateOf("")}
    var checked by rememberSaveable(l.id){mutableStateOf(false)}
    Page{
        block{Heading(l.title,"${l.level} · ${l.subtitle}")}
        block{Panel{Text("Теория",style=MaterialTheme.typography.titleMedium);Text(l.theory,lineHeight=24.sp)}}
        block{Panel{Text("Примеры",style=MaterialTheme.typography.titleMedium);l.examples.forEach{(it,ru)->Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(it,fontWeight=FontWeight.Medium,fontSize=18.sp);Text(ru,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=14.sp)};IconButton(onClick={speak(it)},enabled=ttsReady){Icon(Icons.Default.PlayArrow,"Прослушать $it")}};HorizontalDivider()};if(!ttsReady)Text("Итальянский голос TTS пока недоступен.",fontSize=12.sp)}}
        block{Panel{
            if(q<l.questions.size){val item=l.questions[q];Text("Практика ${q+1}/${l.questions.size}",color=MaterialTheme.colorScheme.secondary);Text(item.prompt,fontWeight=FontWeight.SemiBold,fontSize=19.sp);item.options.forEachIndexed{i,opt->OutlinedButton(onClick={answer=i},modifier=Modifier.fillMaxWidth(),enabled=answer!=item.correct){Text(opt)} };if(answer>=0){Text(if(item.check(answer))"Правильно. ${item.explanation}" else "Попробуй ещё раз. ${item.explanation}",color=MaterialTheme.colorScheme.onSurfaceVariant);if(item.check(answer))Button(onClick={q++;answer=-1},modifier=Modifier.fillMaxWidth()){Text("Далее")}}}
            else if(q<l.questions.size+l.writing.size){
                val exercise=l.writing[q-l.questions.size]
                Text("Самостоятельный ответ ${q-l.questions.size+1}/${l.writing.size}",color=MaterialTheme.colorScheme.secondary)
                Text(exercise.prompt,fontSize=19.sp,fontWeight=FontWeight.SemiBold)
                OutlinedTextField(value=written,onValueChange={written=it;checked=false},modifier=Modifier.fillMaxWidth(),label={Text("По-итальянски")},singleLine=true)
                if(checked){Text(if(exercise.check(written)) "Верно. ${exercise.explanation}" else "Возможный ответ: ${exercise.accepted.first()}. ${exercise.explanation}",color=MaterialTheme.colorScheme.onSurfaceVariant)}
                if(checked && exercise.check(written)) Button(onClick={q++;written="";checked=false},modifier=Modifier.fillMaxWidth()){Text("Далее")}
                else Button(onClick={checked=true},enabled=written.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Проверить")}
                if(checked && !exercise.check(written)) TextButton(onClick={q++;written="";checked=false}){Text("Продолжить после разбора")}
            }
            else {Text("Занятие завершено",fontFamily=FontFamily.Serif,fontSize=24.sp);Text("Все задания просмотрены. Вернись к примерам для закрепления.");Button(onClick=onFinish,modifier=Modifier.fillMaxWidth()){Text("Сохранить результат")}}
        }}
    }
}
@Composable private fun Messenger(history:List<Int>,onHistory:(List<Int>)->Unit,ttsReady:Boolean,speak:(String)->Unit){
    var translations by rememberSaveable{mutableStateOf(true)}
    var resetDialog by rememberSaveable{mutableStateOf(false)}
    if(resetDialog)AlertDialog(onDismissRequest={resetDialog=false},title={Text("Начать историю заново?")},text={Text("История этой переписки будет удалена. Учебный прогресс и избранное сохранятся.")},confirmButton={TextButton(onClick={resetDialog=false;onHistory(emptyList())}){Text("Начать заново")}},dismissButton={TextButton(onClick={resetDialog=false}){Text("Отмена")}})
    val replay=Story.replay(history);val current=replay.last().first
    val state=rememberLazyListState()
    LaunchedEffect(history.size){ if(history.isNotEmpty())state.scrollToItem(replay.size+2) }
    Page(state){
        block{Heading("Messaggi","Roma · Глава ${current.chapter} · ${current.speaker}")}
        block{Row(verticalAlignment=Alignment.CenterVertically){Text("Перевод",modifier=Modifier.weight(1f));Switch(checked=translations,onCheckedChange={translations=it})}}
        replay.forEachIndexed{index,(node,choice)->block("chat-$index"){
            Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
                if(index>0 && replay[index-1].first.chapter!=node.chapter)Text("На следующий день",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.align(Alignment.CenterHorizontally))
                Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth(.90f)){Column(Modifier.padding(14.dp)){Text(node.speaker,color=MaterialTheme.colorScheme.secondary,fontSize=12.sp);Text(node.it,fontSize=18.sp);if(translations)Text(node.ru,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=14.sp);if(ttsReady)TextButton(onClick={speak(node.it)}){Text("Прослушать")}}}
                if(choice!=null)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.primary,modifier=Modifier.fillMaxWidth(.85f)){Column(Modifier.padding(14.dp)){Text(choice.text,color=MaterialTheme.colorScheme.onPrimary,fontSize=17.sp);if(translations)Text(choice.ru,color=MaterialTheme.colorScheme.onPrimary,fontSize=13.sp)}}}
            }
        }}
        block{Panel{if(current.choices.isNotEmpty()){Text("Твой ответ",fontWeight=FontWeight.SemiBold);current.choices.forEachIndexed{i,c->OutlinedButton(onClick={onHistory(history+i)},modifier=Modifier.fillMaxWidth()){Text(c.text+(if(translations)"\n${c.ru}" else ""))}}}else{Text("История сохранена",fontWeight=FontWeight.SemiBold);Text(if(current.id=="museum-end")"Вы договорились обсудить время выставки в пятницу." else "Вы отложили поход на выставку.");Text("Первые две главы завершены.",fontSize=14.sp);OutlinedButton(onClick={resetDialog=true}){Text("Начать знакомство заново")}}}}
    }
}
@Composable private fun Voice(ready:Boolean,speak:(String)->Unit){Page{
    block{Heading("Voce","Сначала слушай, затем повторяй вслух.")}
    if(!ready)block{Panel{Text("Итальянский голос не готов",fontWeight=FontWeight.SemiBold);Text("Установи итальянский голос в настройках синтеза речи Android. Пока можно читать выражения самостоятельно.")}}
    Starter.phrases.take(6).forEach{ p->block(p.id){Panel{Text(p.it,fontSize=23.sp,fontFamily=FontFamily.Serif);Text(p.ru);Button(onClick={speak(p.it)},enabled=ready){Icon(Icons.Default.PlayArrow,null);Spacer(Modifier.width(6.dp));Text("Прослушать и повторить")}}}}
    block{Text("Распознавание и запись речи на этом этапе ещё не реализованы.",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
}}
@Composable private fun Library(favorites:Set<String>,toggle:(String)->Unit,ready:Boolean,speak:(String)->Unit,extra:List<Phrase>,openContent:()->Unit){
    var query by rememberSaveable{mutableStateOf("")};var onlyFavorites by rememberSaveable{mutableStateOf(false)}
    val available=Starter.phrases+extra
    val filtered=findPhrases(query,available).filter{!onlyFavorites || it.id in favorites}
    Page{
        block{Heading("Frasario","Выражения для реальной жизни.")}
        block{OutlinedButton(onClick=openContent,modifier=Modifier.fillMaxWidth()){Text("Дополнительные материалы")}}
        block{OutlinedTextField(value=query,onValueChange={query=it},singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Поиск на русском или итальянском")},leadingIcon={Icon(Icons.Default.Search,null)})}
        block{FilterChip(selected=onlyFavorites,onClick={onlyFavorites=!onlyFavorites},label={Text("Избранное (${available.count{it.id in favorites}})")})}
        if(filtered.isEmpty())block{Text("Ничего не найдено. Измени запрос или фильтр.")}
        filtered.forEach{p->block(p.id){Panel{Row(verticalAlignment=Alignment.CenterVertically){Text(p.context,color=MaterialTheme.colorScheme.secondary,fontSize=12.sp,modifier=Modifier.weight(1f));IconButton(onClick={toggle(p.id)}){Icon(if(p.id in favorites)Icons.Default.Favorite else Icons.Default.FavoriteBorder,if(p.id in favorites)"Убрать из избранного" else "В избранное")}};Text(p.it,fontFamily=FontFamily.Serif,fontSize=23.sp);Text(p.ru);TextButton(onClick={speak(p.it)},enabled=ready){Text("Прослушать")}}}}
    }
}
@Composable private fun Settings(theme:String,onTheme:(String)->Unit){Page{
    block{Heading("Impostazioni","Настройки PARLO")}
    block{Panel{Text("Оформление",fontWeight=FontWeight.SemiBold);listOf("system" to "Как в системе","light" to "Luce — светлая","dark" to "Notte — тёмная").forEach{(id,title)->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=theme==id,onClick={onTheme(id)});Text(title)}}}}
    block{Panel{Text("Конфиденциальность",fontWeight=FontWeight.SemiBold);Text("В этой версии прогресс, избранное и сюжетная история хранятся на телефоне. Сетевой ИИ ещё не подключён. Каталог материалов загружается по заданной тобой ссылке.")}}
}}

@Composable private fun ContentScreen(repo:ContentRepository,installed:List<InstalledPack>,changed:(List<InstalledPack>)->Unit){
    var snapshot by remember { mutableStateOf(repo.cachedCatalog()) }
    var url by rememberSaveable { mutableStateOf(snapshot?.url?.toString().orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    Page {
        block { Heading("Materiali","Дополнительные фразы с GitHub") }
        block { Panel {
            Text("Каталог",style=MaterialTheme.typography.titleMedium)
            OutlinedTextField(value=url,onValueChange={url=it},enabled=!busy,modifier=Modifier.fillMaxWidth(),label={Text("HTTPS-ссылка на catalog.tsv")})
            Button(enabled=!busy && url.isNotBlank(),onClick={scope.launch {busy=true;status="";try{snapshot=withContext(Dispatchers.IO){repo.refresh(url)};status="Каталог обновлён"}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){status="Не удалось открыть каталог: ${e.message.orEmpty().take(180)}"}finally{busy=false}}},modifier=Modifier.fillMaxWidth()){Text("Обновить каталог")}
            if(busy) LinearProgressIndicator(modifier=Modifier.fillMaxWidth())
            if(status.isNotBlank()) Text(status,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text("В этой версии поддерживаются пакеты разговорника. После загрузки они доступны без интернета.",fontSize=13.sp)
        }}
        snapshot?.entries.orEmpty().forEach { entry -> block("catalog-${entry.id}"){Panel{
            val old=installed.firstOrNull{it.entry.id==entry.id}
            Text(entry.title,fontWeight=FontWeight.SemiBold,fontSize=18.sp)
            Text("Версия ${entry.version} · ${(entry.bytes+1023)/1024} КБ",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)
            if(old!=null)Text("На устройстве: версия ${old.entry.version}")
            if(old==null || old.entry.version<entry.version)Button(enabled=!busy,onClick={scope.launch{busy=true;status="";try{val current=snapshot?:error("Нет каталога");val packs=withContext(Dispatchers.IO){repo.download(current,entry);repo.installed()};changed(packs);status="Пакет сохранён. Фразы доступны в словаре."}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){status="Загрузка не удалась: ${e.message.orEmpty().take(180)}"}finally{busy=false}}},modifier=Modifier.fillMaxWidth()){Text(if(old==null)"Скачать" else "Обновить")}
        }}}
        block { Text("Сохранено на устройстве",style=MaterialTheme.typography.titleMedium) }
        if(installed.isEmpty())block { Text("Дополнительных пакетов пока нет.") }
        installed.forEach{ pack -> block("installed-${pack.entry.id}"){Panel{
            Text(pack.entry.title,fontWeight=FontWeight.SemiBold);Text("${pack.phrases.size} фраз · версия ${pack.entry.version}")
            OutlinedButton(enabled=!busy,onClick={scope.launch{busy=true;try{val packs=withContext(Dispatchers.IO){repo.remove(pack.entry.id);repo.installed()};changed(packs);status="Пакет удалён"}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){status="Не удалось удалить пакет"}finally{busy=false}}}){Text("Удалить копию")}
        }}}
    }
}
