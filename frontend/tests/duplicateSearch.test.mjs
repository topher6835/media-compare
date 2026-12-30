import assert from 'node:assert/strict'
import { test } from 'node:test'
import {
  exactDuplicateFilterKey, getExactDuplicateGroup, getExactDuplicateGroups,
  hasDuplicatePathFilters, hasExactDuplicateFilters, parseExactDuplicateFilters,
} from '../src/api/exactDuplicates.ts'

test('duplicate search preserves literal text and combines sources with type filters across list and detail', async (t) => {
  const params = new URLSearchParams('sourceId=9&sourceId=2&sourceId=9&extension=jpg&fileCategory=photo&presentOnly=true')
  params.set('q', ' Été 100%_ + &/a ')
  const filters = parseExactDuplicateFilters(params)
  assert.deepEqual(filters.sourceIds, [2, 9])
  const key = exactDuplicateFilterKey(filters)
  assert.equal(exactDuplicateFilterKey(parseExactDuplicateFilters(new URLSearchParams(key))), key)
  const digest = 'a'.repeat(64)
  const urls = []
  t.mock.method(globalThis, 'fetch', async (url) => {
    urls.push(new URL(url, 'http://localhost'))
    return Response.json({})
  })
  await getExactDuplicateGroups(filters, digest)
  await getExactDuplicateGroup(digest, filters)
  assert.equal(urls[0].searchParams.get('afterDigestHex'), digest)
  assert.equal(urls[1].searchParams.has('afterDigestHex'), false)
  for (const { searchParams } of urls) {
    assert.equal(searchParams.get('q'), 'Été 100%_ + &/a')
    assert.deepEqual(searchParams.getAll('sourceId'), ['2', '9'])
    assert.equal(searchParams.get('extension'), 'JPG')
    assert.equal(searchParams.get('fileCategory'), 'PHOTO')
    assert.equal(searchParams.get('presentOnly'), 'true')
  }
})

test('present count restricts the group list without marking individual paths', () => {
  const filters = parseExactDuplicateFilters(new URLSearchParams('presentOnly=true'))
  assert.equal(hasExactDuplicateFilters(filters), true)
  assert.equal(hasDuplicatePathFilters(filters), false)
  assert.equal(exactDuplicateFilterKey({ fileCategories: [], extensions: [] }), '')
})
