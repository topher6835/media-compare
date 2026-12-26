import assert from 'node:assert/strict'
import { test } from 'node:test'
import { associatedMetadataJob, exactMetadataStatus, metadataAction, metadataHasIssues } from '../src/sources/metadataWorkflow.ts'

const run = (status, createdAtMs, result = null) => ({
  jobId: 7, status, createdAtMs, errorMessage: null,
  stage: { candidatesAttempted: 0, result },
})

test('expired handoff leaves status unknown and only explicit full-scan retry uses prepared authority', async (t) => {
  const calls = []
  const signal = new AbortController().signal
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    const body = options.body && JSON.parse(options.body)
    calls.push([url, body])
    if (body?.indexingScanRunId) return new Response(null, { status: 409 })
    if (url === '/api/sources') return Response.json([{ id: 3, filesystemProfile: 'EXFAT',
      preparationState: 'READY', liveAuthorityAvailable: true, liveAuthorityWindowId: 'current' }])
    return Response.json(run('COMPLETED', 200))
  })
  assert.equal((await exactMetadataStatus(42, [3], false, false, signal)).state, 'unconfirmed')
  assert.equal((await exactMetadataStatus(43, [3], true, true, signal)).state, 'unconfirmed')
  assert.equal((await exactMetadataStatus(42, [3], false, true, signal)).state, 'complete')
  assert.deepEqual(calls, [
    ['/api/media-metadata-runs', { indexingScanRunId: 42 }],
    ['/api/media-metadata-runs', { indexingScanRunId: 43 }],
    ['/api/media-metadata-runs', { indexingScanRunId: 42 }],
    ['/api/sources', undefined],
    ['/api/media-metadata-runs', { authorityWindows: [{ sourceId: 3, windowId: 'current' }] }],
    ['/api/media-metadata-runs/7', undefined],
  ])
})

for (const order of [['Overlap', 'Nested'], ['Nested', 'Overlap']]) {
  test(`standalone retry requires full coverage with ${order[0]} registered first`, async (t) => {
    const sources = order.map((name, i) => ({
      id: i + 1, name, preparationState: 'READY', filesystemProfile: 'EXFAT',
      liveAuthorityAvailable: name === 'Nested', liveAuthorityWindowId: name === 'Nested' ? 'nested' : null,
    }))
    const nested = sources.find(s => s.name === 'Nested')
    const parent = sources.find(s => s.name === 'Overlap')
    const scan = 50 + nested.id
    const retry = (id, ids) => exactMetadataStatus(id, ids, false, true, new AbortController().signal)
    const submitted = []
    t.mock.method(globalThis, 'fetch', async (url, options) => {
      const body = options.body && JSON.parse(options.body)
      if (body?.indexingScanRunId) return new Response(null, { status: 409 })
      if (url === '/api/sources') return Response.json(sources)
      if (body) submitted.push(body.authorityWindows)
      return Response.json({ ...run('COMPLETED', 200), jobId: submitted.length })
    })
    assert.equal((await retry(scan, [1, 2])).state, 'unconfirmed')
    assert.deepEqual(submitted, [])
    assert.equal((await retry(scan + 10, [nested.id])).state, 'complete')
    assert.deepEqual(submitted, [[{ sourceId: nested.id, windowId: 'nested' }]])
    assert.equal(associatedMetadataJob(scan), undefined)
    parent.liveAuthorityAvailable = true
    parent.liveAuthorityWindowId = 'parent'
    assert.equal((await retry(scan, [1, 2])).state, 'complete')
    assert.deepEqual(submitted[1], sources.map(s => ({ sourceId: s.id, windowId: s.liveAuthorityWindowId })))
    assert.equal(associatedMetadataJob(scan), 2)
  })
}

test('missing exact Job stops immediately and repeated server errors stop without a new POST', async (t) => {
  const calls = []
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    calls.push(url)
    if (options.body) return Response.json(run('RUNNING', 200))
    return new Response(null, { status: calls.length === 2 ? 404 : 500 })
  })
  const check = (scan, failures) => exactMetadataStatus(scan, [3], false, false, new AbortController().signal, failures)
  assert.equal((await check(70, 0)).state, 'unconfirmed')
  assert.equal((await check(71, 0)).state, 'unavailable')
  assert.equal((await check(71, 1)).state, 'unavailable')
  assert.equal((await check(71, 2)).state, 'unconfirmed')
  assert.equal(calls.filter(url => url === '/api/media-metadata-runs').length, 2)
  assert.equal(calls.filter(url => url === '/api/media-metadata-runs/7').length, 4)
})

test('a transient GET error keeps polling the exact Job and only confirmed failure reports failed', async (t) => {
  const calls = []
  const check = () => exactMetadataStatus(44, [3], false, false, new AbortController().signal)
  t.mock.method(globalThis, 'fetch', async (url) => {
    calls.push(url)
    if (calls.length === 3) return new Response(null, { status: 500 })
    return Response.json(run(calls.length === 4 ? 'FAILED' : 'RUNNING', 200))
  })
  assert.equal((await check()).state, 'running')
  assert.equal((await check()).state, 'unavailable')
  assert.equal((await check()).state, 'failed')
  assert.deepEqual(calls, ['/api/media-metadata-runs', ...Array(3).fill('/api/media-metadata-runs/7')])
})

test('native folder-only reload follows the returned Job and explicit retry identifies the failed attempt', async (t) => {
  const calls = []
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    calls.push(options.body ? JSON.parse(options.body) : url)
    const retry = calls.length > 2
    return Response.json({ ...run(retry ? 'COMPLETED' : 'FAILED', 200), jobId: retry ? 9 : 8 })
  })
  const check = retry => exactMetadataStatus(80, null, true, retry, new AbortController().signal)
  assert.equal((await check(false)).state, 'failed')
  assert.equal((await check(true)).state, 'complete')
  assert.equal((await check(false)).run.jobId, 9)
  assert.deepEqual(calls, [
    { indexingScanRunId: 80 }, '/api/media-metadata-runs/8',
    { indexingScanRunId: 80, retryOfJobId: 8 }, '/api/media-metadata-runs/9', '/api/media-metadata-runs/9',
  ])
})

test('fresh completed indexing starts metadata exactly when no newer pass exists', () => {
  assert.equal(metadataAction(200, { active: null, latest: null }), 'start')
  assert.equal(metadataAction(200, { active: null, latest: run('COMPLETED', 199) }), 'start')
  assert.equal(metadataAction(200, { active: null, latest: run('COMPLETED', 200) }), 'complete')
})

test('reload polls an active durable job and does not duplicate it', () => {
  const active = run('RUNNING', 200)
  assert.equal(metadataAction(200, { active, latest: active }), 'poll')
  assert.equal(metadataAction(300, { active, latest: active }), 'poll')
})

test('failed pass waits for explicit retry and unsupported formats are normal completion', () => {
  assert.equal(metadataAction(200, { active: null, latest: run('FAILED', 200) }), 'failed')
  assert.equal(metadataHasIssues(run('COMPLETED', 200, {
    completedAvailable: 1, completedUnsupported: 1, failed: 0,
    staleOrUnavailable: 0, completedWithIssues: false,
  })), false)
  assert.equal(metadataHasIssues(run('COMPLETED', 200, {
    completedAvailable: 1, completedUnsupported: 0, failed: 0,
    staleOrUnavailable: 0, completedWithIssues: false,
  })), false)
  assert.equal(metadataHasIssues(run('COMPLETED', 200, {
    completedAvailable: 1, completedUnsupported: 1, failed: 1,
    staleOrUnavailable: 0, completedWithIssues: true,
  })), true)
})
