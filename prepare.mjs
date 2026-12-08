import {cp, mkdir} from 'node:fs/promises'
const source = 'node_modules/pdfjs-dist'
await mkdir('www/pdf', {recursive:true})
for (const name of ['pdf.min.mjs','pdf.worker.min.mjs']) {
  await cp(source + '/legacy/build/' + name,'www/pdf/' + name)
}
await cp(source + '/cmaps','www/pdf/cmaps',{recursive:true})
await cp(source + '/LICENSE','www/pdf/LICENSE')
