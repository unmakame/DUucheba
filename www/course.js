export function buildCourse(title, text, count = 0) {
  const tokens = line => line.match(/[\p{L}\p{N}]+/gu) || []
  const sentences = text.split(/\n+|(?<=[.!?])\s+/u).map(line => line.trim()).filter(line => tokens(line).length >= 2)
  if (!sentences.length) throw Error('Добавь хотя бы одно предложение из двух слов.')
  const size = count || Math.min(12, Math.ceil(sentences.length / 4))
  if (!Number.isInteger(size) || size < 1 || size > sentences.length) throw Error('Число разделов должно быть от 1 до ' + sentences.length)
  const vocabulary = [...new Set(sentences.flatMap(tokens))]
  const sections = Array.from({length:size}, (_, i) => {
    const lines = sentences.slice(Math.floor(i * sentences.length / size), Math.floor((i + 1) * sentences.length / size))
    const questions = lines.map(source => {
      const answer = tokens(source).sort((a,b) => b.length - a.length)[0]
      const options = [answer, ...vocabulary.filter(word => word.toLowerCase() !== answer.toLowerCase()).sort((a,b) => Math.abs(a.length-answer.length) - Math.abs(b.length-answer.length)).slice(0,2)]
      for (let j = options.length - 1; j > 0; j--) {
        const k = Math.floor(Math.random() * (j + 1))
        ;[options[j],options[k]] = [options[k],options[j]]
      }
      return {source, prompt:source.replace(answer,'_____'), answer, options}
    })
    return {title:tokens(lines[0]).slice(0,5).join(' '), questions, progress:0}
  })
  return {title:title.trim() || 'Мой конспект', sections}
}
