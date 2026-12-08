package app.duucheba.mobile

import org.json.JSONObject

data class Course(val name: String, val text: String, val count: Int, val steps: MutableList<Int>) {
    val sections = split(text, count)
    val terms = sections.flatten().flatMap { words(it) }.distinctBy { it.lowercase() }
    fun json() = JSONObject().put("name", name).put("text", text).put("count", count)
        .put("steps", org.json.JSONArray(steps))

    companion object {
        fun words(line: String) = Regex("[\\p{L}\\p{N}]+").findAll(line).map { it.value }.toList()
        fun split(text: String, count: Int): List<List<String>> {
            require(text.length <= 100000) { "Максимум 100 000 символов" }
            val lines = text.split(Regex("\\n+|(?<=[.!?])\\s+")).map { it.trim() }.filter { words(it).size >= 2 }
            val n = if (count == 0) ((lines.size + 3) / 4).coerceIn(1,12) else count
            require(n in 1..lines.size) { "Добавьте предложения или уменьшите число разделов" }
            return List(n) { i -> lines.subList(i * lines.size / n, (i+1) * lines.size / n) }
        }
        fun create(name: String,text: String,count: Int): Course {
            val size = split(text,count).size
            return Course(name.trim().ifEmpty { "Мой конспект" },text,count,MutableList(size){0})
        }
        fun load(obj: JSONObject): Course {
            val steps = obj.getJSONArray("steps")
            return Course(obj.getString("name"),obj.getString("text"),obj.getInt("count"),MutableList(steps.length()){ steps.getInt(it) })
        }
    }
}
