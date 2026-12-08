export async function readNotes(file) {
  if (!file.name.toLowerCase().endsWith('.pdf')) {
    if (file.size > 400000) throw Error('Файл слишком большой.')
    return file.text()
  }
  if (file.size > 20 * 1024 * 1024) throw Error('Максимальный размер PDF — 20 МБ.')
  const pdf = await import('./pdf/pdf.min.mjs')
  pdf.GlobalWorkerOptions.workerSrc = new URL('./pdf/pdf.worker.min.mjs',import.meta.url).href
  const doc = await pdf.getDocument({data:await file.arrayBuffer(),isEvalSupported:false,cMapUrl:new URL('./pdf/cmaps/',import.meta.url).href,cMapPacked:true}).promise
  try {
    let text = ''
    for (let page = 1; page <= doc.numPages; page++) {
      const content = await (await doc.getPage(page)).getTextContent()
      text += content.items.map(item => item.str || '').join(' ') + '\n'
      if (text.length > 100000) throw Error('Максимум 100 000 символов.')
    }
    if (!text.trim()) throw Error('Нужен PDF с текстовым слоем. Для скана вставь распознанный текст.')
    return text
  } finally {await doc.destroy()}
}
