import test from 'node:test'
import assert from 'node:assert/strict'
import {buildCourse} from './www/course.js'
test('Разделы сохраняют порядок материала и исходные ответы', () => {
  const text = 'Алгоритм задаёт порядок действий. Переменная хранит значение. Цикл повторяет команды.'
  const course = buildCourse('Информатика',text,2)
  assert.equal(course.sections.length,2)
  const questions = course.sections.flatMap(section => section.questions)
  assert.equal(questions.map(q => q.source).join(' '),text)
  for (const q of questions) {
    assert.ok(q.options.includes(q.answer))
    assert.equal(q.prompt.replace('_____',q.answer),q.source)
  }
})
test('Автоматическое деление и ошибки ввода', () => {
  assert.equal(buildCourse('','A matrix has rows.').sections.length,1)
  assert.throws(() => buildCourse('',''))
  assert.throws(() => buildCourse('','A matrix has rows.',2))
})
