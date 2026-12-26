import { ApiError } from '../api/http.ts'
import { getMediaMetadataRun, startMediaMetadataRun, type MediaMetadataRun, type MediaMetadataStatus } from '../api/mediaMetadata.ts'
import { getSources, sourceAuthorityWindows } from '../api/sources.ts'

export type MetadataAction = 'start' | 'poll' | 'complete' | 'failed'

export function metadataAction(
  indexingFinishedAtMs: number,
  status: MediaMetadataStatus,
): MetadataAction {
  if (status.active) return 'poll'
  const latest = status.latest
  if (!latest || latest.createdAtMs < indexingFinishedAtMs) return 'start'
  return latest.status === 'COMPLETED' ? 'complete' : 'failed'
}

export function metadataHasIssues(run: MediaMetadataRun): boolean {
  const result = run.stage.result
  return result !== null && (result.failed > 0 || result.staleOrUnavailable > 0)
}

const associatedMetadataJobs = new Map<number, number>()

export function rememberAssociatedMetadataJob(scanRunId: number, jobId: number): void {
  associatedMetadataJobs.set(scanRunId, jobId)
}

export function associatedMetadataJob(scanRunId: number): number | undefined {
  return associatedMetadataJobs.get(scanRunId)
}

export function metadataReadFailure(error: unknown, consecutiveFailures: number) {
  if (error instanceof ApiError && error.status === 404) return 'unconfirmed'
  return consecutiveFailures >= 3 ? 'unconfirmed' : 'unavailable'
}

export async function exactMetadataStatus(
  scanRunId: number, sourceIds: readonly number[] | null, limitedScan: boolean,
  forceRetry: boolean, signal: AbortSignal, previousFailures = 0,
) {
  let jobId = associatedMetadataJob(scanRunId)
  if (jobId === undefined || forceRetry) {
    try {
      let started: MediaMetadataRun
      try {
        const retryNative = limitedScan && sourceIds === null && forceRetry && jobId !== undefined
        started = await startMediaMetadataRun(retryNative
          ? { indexingScanRunId: scanRunId, retryOfJobId: jobId }
          : { indexingScanRunId: scanRunId })
      } catch (error) {
        if (limitedScan || !forceRetry || !sourceIds?.length || !(error instanceof ApiError) || error.status !== 409) throw error
        const sources = await getSources(signal)
        // A standalone Job can represent this scan only if every Source is covered.
        const authorityWindows = sourceIds.flatMap((id) => {
          const source = sources.find((item) => item.id === id)
          if (source?.filesystemProfile !== 'EXFAT') throw error
          return sourceAuthorityWindows(source)
        })
        if (signal.aborted) throw error
        started = await startMediaMetadataRun({ authorityWindows })
      }
      jobId = started.jobId
      rememberAssociatedMetadataJob(scanRunId, jobId)
    } catch {
      // The handoff can expire or disappear on restart. Global latest cannot identify this scan's Job.
      return { scanRunId, state: 'unconfirmed', run: null } as const
    }
  }
  try {
    const run = await getMediaMetadataRun(jobId, signal)
    const state = run.status === 'COMPLETED' ? 'complete' : run.status === 'FAILED' ? 'failed' : 'running'
    return { scanRunId, state, run } as const
  } catch (error) {
    return { scanRunId, state: metadataReadFailure(error, previousFailures + 1), run: null } as const
  }
}
