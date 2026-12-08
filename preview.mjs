import http from 'node:http'
import path from 'node:path'
import {readFile} from 'node:fs/promises'
import {fileURLToPath} from 'node:url'
const root = fileURLToPath(new URL('./www/',import.meta.url))
const types = {'.html':'text/html; charset=utf-8','.css':'text/css','.js':'text/javascript','.mjs':'text/javascript','.png':'image/png'}
http.createServer(async (req,res) => {
  try {
    const url = new URL(req.url,'http://localhost')
    const file = path.resolve(root,'.' + decodeURIComponent(url.pathname === '/' ? '/index.html' : url.pathname))
    if (path.relative(root,file).startsWith('..')) throw Error()
    const body = await readFile(file)
    res.writeHead(200,{'Content-Type':types[path.extname(file)] || 'application/octet-stream'})
    res.end(body)
  } catch {res.writeHead(404);res.end()}
}).listen(4173,'127.0.0.1',() => console.log('http://127.0.0.1:4173'))
