import {readNotes} from './import.js'
import {buildCourse} from './course.js'

const el = id => document.getElementById(id)
const demo = buildCourse('Первые шаги в фотографии', 'Диафрагма регулирует количество света. Выдержка определяет время экспозиции. Фокусировка задаёт плоскость резкости.', 3)
const key = 'trail.library.v1'
let state = JSON.parse(localStorage.getItem(key) || 'null') || {courses:[demo], active:0}
let section, index, selected, checked
function save() {
  localStorage.setItem(key, JSON.stringify(state))
}
function show(id) {
  for (const page of document.querySelectorAll('main > section')) page.hidden = page.id !== id
  document.querySelector('main').scrollTop = 0
}
function course() { return state.courses[state.active] }
function map() {
  show('map')
  el('title').textContent = course().title
  el('library').replaceChildren(...state.courses.map((c,i) => new Option(c.title,i,false,i === state.active)))
  el('library').hidden = state.courses.length === 1
  const sections = course().sections
  el('route').replaceChildren(...sections.map((s,i) => {
    const button = document.createElement('button')
    button.textContent = (s.progress === s.questions.length ? '✓ ' : (i+1) + '. ') + s.title
    button.onclick = () => start(s)
    return button
  }))
  const done = sections.filter(s => s.progress === s.questions.length).length
  el('summary').textContent = 'Прогресс курса · ' + done + ' из ' + sections.length
  el('bar').max = sections.length
  el('bar').value = done
  el('resume').textContent = done === sections.length ? 'Повторить →' : 'Продолжить →'
}
function start(s) {
  section = s
  index = s.progress % s.questions.length
  show('lesson')
  question()
}
function question() {
  selected = ''
  checked = false
  const q = section.questions[index]
  const typed = index % 2 === 1
  el('step').textContent = (index+1) + ' из ' + section.questions.length
  el('instruction').textContent = typed ? 'Впиши слово из конспекта' : 'Выбери пропущенное слово'
  el('prompt').textContent = q.prompt
  el('quote').textContent = q.source
  document.querySelector('details').open = false
  el('typed').value = ''
  el('typed').hidden = !typed
  el('options').replaceChildren()
  if (!typed) for (const option of q.options) {
    const button = document.createElement('button')
    button.textContent = option
    button.onclick = () => {
      selected = option
      for (const b of el('options').children) b.classList.toggle('selected', b === button)
      el('check').disabled = false
    }
    el('options').append(button)
  }
  el('feedback').textContent = ''
  el('check').disabled = true
  el('typed').disabled = false
  el('check').textContent = 'Проверить'
}
el('typed').oninput = () => {selected = el('typed').value.trim(); el('check').disabled = !selected}
el('check').onclick = () => {
  const q = section.questions[index]
  if (checked) {
    section.progress = Math.max(section.progress, ++index)
    save()
    if (index === section.questions.length) map()
    else question()
    return
  }
  if (selected.toLocaleLowerCase() !== q.answer.toLocaleLowerCase()) {
    el('feedback').textContent = 'Попробуй ещё раз. Можно посмотреть отрывок ниже.'
    return
  }
  checked = true
  el('feedback').textContent = 'Верно!'
  for (const b of el('options').children) b.disabled = true
  el('typed').disabled = true
  el('check').textContent = index+1 === section.questions.length ? 'Завершить раздел' : 'Дальше →'
}
el('resume').onclick = () => start(course().sections.find(s => s.progress < s.questions.length) || course().sections[0])
el('library').onchange = () => {state.active = Number(el('library').value); save(); map()}
el('upload').onclick = () => show('importer')
for (const b of document.querySelectorAll('.back')) b.onclick = map
el('file').onchange = async () => {
  const file = el('file').files[0]
  if (!file) return
  try {

    const text = await readNotes(file)
    if (text.length > 100000) throw Error('Максимум 100 000 символов.')
    el('notes').value = text
    el('name').value ||= file.name.replace(/\.[^.]+$/, '')
    el('error').textContent = ''
  } catch (err) {el('error').textContent = err.message}
}
document.querySelector('form').onsubmit = event => {
  event.preventDefault()
  try {
    const added = buildCourse(el('name').value,el('notes').value,Number(el('count').value))
    const next = {courses:[...state.courses,added], active:state.courses.length}
    localStorage.setItem(key,JSON.stringify(next))
    state = next
    event.target.reset()
    el('error').textContent = ''
    map()
  } catch (err) {el('error').textContent = err.name === 'QuotaExceededError' ? 'Память заполнена. Попробуй более короткий конспект.' : err.message}
}
map()

