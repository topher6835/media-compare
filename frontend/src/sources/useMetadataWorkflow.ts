import { useEffect, useState } from 'react'
import { ApiError } from '../api/http.ts'
import { getMediaMetadataStatus, startMediaMetadataRun, type MediaMetadataRun } from '../api/mediaMetadata.ts'
import { metadataAction, exactMetadataStatus, metadataReadFailure } from './metadataWorkflow.ts'

const pollIntervalMs = 1500

export interface MetadataPhase {
  scanRunId: number
  state: 'checking' | 'running' | 'complete' | 'failed' | 'unavailable' | 'unconfirmed'
  run: MediaMetadataRun | null
}

export function useMetadataWorkflow(scanRunId: number | null, finishedAtMs: number | null, exfatScanSourceIds: readonly number[] | null, limitedScan = false) {
  const [phase, setPhase] = useState<MetadataPhase | null>(null)
  const [retry, setRetry] = useState<{ scanRunId: number; count: number } | null>(null)

  useEffect(() => {
    if (scanRunId === null || finishedAtMs === null) return
    const controller = new AbortController()
    let timer: number | undefined
    let forceRetry = retry?.scanRunId === scanRunId
    let readFailures = 0

    async function followExact() {
      const next = await exactMetadataStatus(scanRunId!, exfatScanSourceIds, limitedScan, forceRetry, controller.signal, readFailures)
      if (controller.signal.aborted) return
      forceRetry = false
      readFailures = next.state === 'unavailable' ? readFailures + 1 : 0
      setPhase(next)
      if (next.state === 'running' || next.state === 'unavailable') {
        timer = window.setTimeout(followExact, pollIntervalMs)
      }
    }

    async function check() {
      try {
        const status = await getMediaMetadataStatus(controller.signal)
        readFailures = 0
        if (controller.signal.aborted) return
        const action = metadataAction(finishedAtMs!, status)
        if (action === 'complete' || (action === 'failed' && !forceRetry)) {
          setPhase({ scanRunId: scanRunId!, state: action, run: status.latest })
          return
        }
        if (action === 'poll') {
          setPhase({ scanRunId: scanRunId!, state: 'running', run: status.active })
          timer = window.setTimeout(check, pollIntervalMs)
          return
        }
        // A retry is explicit. A normal start happens only when no newer durable pass exists.
        forceRetry = false
        setPhase({ scanRunId: scanRunId!, state: 'running', run: null })
        try {
          await startMediaMetadataRun()
        } catch (error: unknown) {
          if (!(error instanceof ApiError && (error.status === 409 || error.status === 503))) {
            // The request outcome may be uncertain. Read durable status before any new POST.
            if (!controller.signal.aborted) {
              setPhase({ scanRunId: scanRunId!, state: 'unavailable', run: null })
            }
          }
        }
        if (!controller.signal.aborted) timer = window.setTimeout(check, pollIntervalMs)
      } catch (error) {
        if (controller.signal.aborted) return
        const state = metadataReadFailure(error, ++readFailures)
        setPhase({ scanRunId: scanRunId!, state, run: null })
        if (state === 'unavailable') timer = window.setTimeout(check, pollIntervalMs)
      }
    }

    if (limitedScan || exfatScanSourceIds !== null) void followExact()
    else void check()
    return () => {
      controller.abort()
      if (timer !== undefined) window.clearTimeout(timer)
    }
  }, [scanRunId, finishedAtMs, retry, exfatScanSourceIds, limitedScan])

  return {
    phase: phase?.scanRunId === scanRunId ? phase : null,
    retryMetadata: () => {
      if (scanRunId === null) return
      setPhase({ scanRunId, state: 'checking', run: null })
      setRetry((value) => ({ scanRunId, count: (value?.count ?? 0) + 1 }))
    },
  }
}
