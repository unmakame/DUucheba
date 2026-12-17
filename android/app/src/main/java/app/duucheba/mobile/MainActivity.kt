package app.duucheba.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.*
import org.json.JSONArray
import java.io.ByteArrayOutputStream

private val cream = Color(0xffffefcf)
private val ink = Color(0xff163d35)
private val coral = Color(0xffba442a)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)
        setContent { Trail() }
    }

    @Composable
    private fun Trail() {
        val prefs = remember { getSharedPreferences("trail", MODE_PRIVATE) }
        val courses = remember {
            val data = JSONArray(prefs.getString("library","[]"))
            mutableStateListOf<Course>().apply {
                repeat(data.length()) { add(Course.load(data.getJSONObject(it))) }
                if (isEmpty()) add(Course.create("Первые шаги в фотографии","Диафрагма регулирует количество света. Выдержка определяет время экспозиции. Фокусировка задаёт плоскость резкости.",3))
            }
        }
        var active by rememberSaveable { mutableIntStateOf(prefs.getInt("active",0).coerceIn(courses.indices)) }
        val course = courses[active]
        var screen by rememberSaveable { mutableStateOf("map") }
        var section by rememberSaveable { mutableIntStateOf(0) }
        var step by rememberSaveable { mutableIntStateOf(0) }
        var name by rememberSaveable { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var count by rememberSaveable { mutableStateOf("") }
        var error by remember { mutableStateOf("") }
        var loading by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        fun save() {
            prefs.edit().putString("library", JSONArray(courses.map { it.json() }).toString()).putInt("active",active).apply()
        }
        fun start(i: Int) {
            section = i
            step = course.steps[i] % course.sections[i].size
            screen = "lesson"
        }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) scope.launch {
                loading = true
                try {
                    notes = withContext(Dispatchers.IO) {
                        val bytes = contentResolver.openInputStream(uri)!!.use { input ->
                            val out = ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                require(out.size()+n <= 20971520) { "Файл больше 20 МБ" }
                                out.write(buffer,0,n)
                            }
                            out.toByteArray()
                        }
                        val value = if (bytes.take(5).toByteArray().decodeToString() == "%PDF-")
                            PDDocument.load(bytes).use { PDFTextStripper().getText(it) } else bytes.decodeToString()
                        require(value.isNotBlank() && value.length <= 100000) { "Нужен текст до 100 000 символов" }
                        value
                    }
                    error = ""
                } catch (e: Exception) { error = e.localizedMessage ?: "Ошибка чтения" }
                loading = false
            }
        }
        BackHandler(screen != "map") { screen = "map" }
        Box(Modifier.fillMaxSize()) {
            Image(painterResource(R.drawable.trail),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            key(screen,section,step) {
                Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                    when(screen) {
                        "map" -> {
                            Panel {
                                Text(course.name,fontSize=30.sp)
                                var open by remember { mutableStateOf(false) }
                                if (courses.size > 1) {
                                    TextButton({ open=true }) { Text("Выбрать курс") }
                                    DropdownMenu(open,{open=false}) {
                                        courses.forEachIndexed { i,c -> DropdownMenuItem({Text(c.name)},{active=i;save();open=false}) }
                                    }
                                }
                                Action("↑ Загрузить конспект") { screen="import" }
                            }
                            Spacer(Modifier.height(24.dp))
                            course.sections.forEachIndexed { i,lines ->
                                Box(Modifier.fillMaxWidth(),contentAlignment=if(i%2==0) Alignment.CenterStart else Alignment.CenterEnd) {
                                    Button({start(i)},Modifier.fillMaxWidth(.84f),colors=ButtonDefaults.buttonColors(containerColor=cream,contentColor=ink)) {
                                        Text((if(course.steps[i]==lines.size) "✓ " else "${i+1}. ") + Course.words(lines.first()).take(5).joinToString(" "))
                                    }
                                }
                            }
                            Panel {
                                val next = course.sections.indices.firstOrNull { course.steps[it] < course.sections[it].size }
                                Text("Пройдено разделов: " + course.sections.indices.count { course.steps[it]==course.sections[it].size } + " из " + course.sections.size)
                                Action(if(next==null) "Повторить" else "Продолжить →") { start(next ?: 0) }
                            }
                        }
                        "import" -> Panel {
                            TextButton({screen="map"}) {Text("← Карта")}
                            Text("Новый конспект",fontSize=26.sp)
                            OutlinedTextField(name,{name=it},label={Text("Название курса")})
                            Action(if(loading) "Читаю…" else "Открыть файл",!loading) { picker.launch(arrayOf("application/pdf","text/*","application/octet-stream")) }
                            OutlinedTextField(notes,{notes=it},label={Text("Текст конспекта")},minLines=4,maxLines=8)
                            OutlinedTextField(count,{count=it},label={Text("Число разделов · авто")})
                            Text(error)
                            Action("Создать курс",!loading) {
                                try {
                                    courses.add(Course.create(name,notes,if(count.isBlank()) 0 else count.toIntOrNull() ?: -1))
                                    active=courses.lastIndex;save();name="";notes="";count="";error="";screen="map"
                                } catch(e: IllegalArgumentException) {error=e.message.orEmpty()}
                            }
                        }
                        else -> {
                            val lines = course.sections[section]
                            val source = lines[step]
                            val fact = source.trimEnd('.', '!', '?')
                            val definition = Regex("""^(.+?)\s+[—–]\s+(.+)$""").matchEntire(fact)
                            val relation = Regex("""^(.+?)\s+(состоит из|зависит от|приводит к|используется для)\s+(.+)$""", RegexOption.IGNORE_CASE).matchEntire(fact)
                            val prompt = relation?.let {
                                val start = when(it.groupValues[2].lowercase()) {
                                    "состоит из" -> "Из чего состоит"
                                    "зависит от" -> "От чего зависит"
                                    "приводит к" -> "К чему приводит"
                                    else -> "Для чего используется"
                                }
                                "$start ${it.groupValues[1]}?"
                            }
                                ?: definition?.let { "Что такое ${it.groupValues[1]}?" }
                                ?: "Какое утверждение подтверждает конспект?"
                            val answer = definition?.groupValues?.get(2) ?: relation?.groupValues?.get(3) ?: fact
                            val distractors = definition?.let {
                                course.sections.flatten().mapNotNull { line ->
                                    Regex("""^(.+?)\s+[—–]\s+(.+)$""").matchEntire(line.trimEnd('.', '!', '?'))?.groupValues?.get(2)
                                }.filterNot { it.equals(answer,true) }.distinct().take(2)
                            }.orEmpty()
                            val typed = relation != null || (definition != null && (step % 2 == 1 || distractors.isEmpty()))
                            var choice by rememberSaveable { mutableStateOf("") }
                            var feedback by rememberSaveable { mutableStateOf("") }
                            var correct by rememberSaveable { mutableStateOf(false) }
                            var quote by rememberSaveable { mutableStateOf(false) }
                            Panel {
                                TextButton({screen="map"}) {Text("← Карта")}
                                Text("Задание ${step+1} из ${lines.size}")
                                LinearProgressIndicator(progress={ (step+1f)/lines.size },modifier=Modifier.fillMaxWidth())
                            }
                            Spacer(Modifier.height(68.dp))
                            Panel {
                                Text("Ответь по конспекту",fontSize=16.sp)
                                Text(prompt,fontSize=24.sp)
                                if(!typed) {
                                    val options = remember { (distractors.ifEmpty { listOf("В конспекте сказано обратное: утверждение «$answer» неверно.") } + answer).shuffled() }
                                    options.forEach { word ->
                                        FilterChip(selected=choice==word,onClick={choice=word;feedback=""},label={Text(word)},enabled=!correct)
                                    }
                                } else OutlinedTextField(choice,{choice=it},enabled=!correct,label={Text("Ответ")})
                                TextButton({quote=!quote}) {Text("К конспекту")}
                                if(quote) Text(source)
                                if(feedback.isNotEmpty()) Text(feedback)
                                Action(if(correct) "Дальше →" else "Проверить",choice.isNotBlank()) {
                                    if(correct) {
                                        course.steps[section]=maxOf(course.steps[section],step+1)
                                        save()
                                        if(step+1==lines.size) screen="map" else step++
                                    } else {
                                        correct=choice.trim().equals(answer,true)
                                        feedback=if(correct) "Верно!" else "Попробуй ещё раз"
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.()->Unit) {
    Surface(shape=RoundedCornerShape(24.dp),color=cream,contentColor=ink,shadowElevation=4.dp) {
        Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}

@Composable
private fun Action(title:String,enabled:Boolean=true,click:()->Unit) {
    Button(click,Modifier.fillMaxWidth(),enabled=enabled,colors=ButtonDefaults.buttonColors(containerColor=coral)) {Text(title)}
}
