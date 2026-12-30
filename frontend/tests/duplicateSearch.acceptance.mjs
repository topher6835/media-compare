// From frontend after npm run build: set MEDIA_COMPARE_CHROME to the Chrome
// executable, then run node tests/duplicateSearch.acceptance.mjs.
import assert from 'node:assert/strict'
import { execFile } from 'node:child_process'
import { mkdtemp, readFile, rm } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { promisify } from 'node:util'
import { preview } from 'vite'

function browserCheck() {
  const group = digit => ({
    digestHex: digit.repeat(64), representative: null, sizeBytes: 100,
    potentialStorageSavingsBytes: 100, contentRecordCount: 2, sourceCount: 1,
    presentOccurrenceCount: 2, missingOccurrenceCount: 0,
  })
  let finishFirst, lastList
  window.fetch = async input => {
    const { pathname, searchParams } = new URL(input, location.href)
    if (pathname.includes('catalog-operations')) return Response.json({ runtimeId: 'a'.repeat(36) })
    if (pathname.endsWith('/sources')) return Response.json([{ id: 1, name: 'East' }])
    if (pathname.endsWith('/filter-options')) return Response.json({ extensions: [] })
    if (!pathname.endsWith('/exact-duplicate-groups')) return new Response(null, { status: 404 })
    lastList = searchParams.toString()
    const query = searchParams.get('q')
    const more = searchParams.has('afterDigestHex')
    if (query === 'first' && more) await new Promise(resolve => { finishFirst = resolve })
    const digit = query === 'first' ? 'a' : 'b'
    return Response.json({
      groups: query ? [group(more ? 'c' : digit)] : [],
      nextAfterDigestHex: query && !more ? digit.repeat(64) : null,
    })
  }
  const get = selector => document.querySelector(selector)
  const field = () => get('[name=q]')
  const tick = () => new Promise(resolve => setTimeout(resolve, 25))
  async function until(check, label) {
    for (let i = 0; i < 50; i++) {
      if (check()) return
      await tick()
    }
    throw Error(label + ' ' + lastList + ' ' + document.body.innerText.slice(-190))
  }
  async function search(value) {
    field().value = value
    field().form.requestSubmit()
    await until(() => get('.duplicate-card .detail-link')?.href.includes('q=' + value) && get('.load-more-row button:enabled'), value)
    get('.load-more-row button').click()
  }
  window.onload = async () => {
    try {
      await until(() => get('.empty-panel button'), 'filtered empty list')
      field().value = 'unsubmitted'
      get('.empty-panel button').click()
      await until(() => !location.search && lastList === 'limit=50', 'clear list filters')
      if (field().value || get('.duplicate-search input:checked')) throw Error('stale filter controls')

      await search('first')
      await until(() => finishFirst, 'pending page')
      await search('second')
      const twoCards = () => document.querySelectorAll('.duplicate-card').length === 2
      await until(twoCards, 'second page')
      finishFirst()
      await tick()
      get('.duplicate-card .detail-link').click()
      await until(() => get('.back-button'), 'detail navigation')
      get('.back-button').click()
      await until(twoCards, 'second search lost its loaded page on return')
      if (!get('.duplicate-card .detail-link').href.includes('b'.repeat(64))) throw Error('wrong search')
      document.title = 'PASS'
    } catch (error) {
      document.title = 'FAIL ' + error
    }
  }
}

const chrome = process.env.MEDIA_COMPARE_CHROME
assert.ok(chrome, 'Set MEDIA_COMPARE_CHROME')
const html = (await readFile('dist/index.html', 'utf8'))
  .replace('<head>', '<head><script>(' + browserCheck.toString() + ')()</script>')
const server = await preview({
  configFile: false,
  preview: { host: '127.0.0.1', port: 0 },
  plugins: [{
    name: 'duplicate-search-check',
    configurePreviewServer({ middlewares }) {
      middlewares.use((req, res, next) => {
        if (!req.url.startsWith('/duplicates?')) return next()
        res.setHeader('Content-Type', 'text/html')
        res.end(html)
      })
    },
  }],
})
const profile = await mkdtemp(join(tmpdir(), 'duplicate-search-'))
try {
  const { stdout } = await promisify(execFile)(chrome, [
    '--headless=new', '--no-first-run', '--disable-background-networking',
    '--user-data-dir=' + profile, '--virtual-time-budget=6000', '--dump-dom',
    server.resolvedUrls.local[0] + 'duplicates?sourceId=1&presentOnly=true&fileCategory=PHOTO&extension=JPG',
  ], { timeout: 20000 })
  assert.equal(stdout.match(/<title>(.*?)<\/title>/s)?.[1], 'PASS')
  console.log('Clear filters and out-of-order pagination passed with simulated API responses.')
} finally {
  await server.close()
  await rm(profile, { recursive: true, force: true, maxRetries: 3 })
}
