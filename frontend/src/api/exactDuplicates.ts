import { runCatalogOperation } from './catalogOperations.ts'
import { requestJson } from './http.ts'
import type { MediaLibraryItem } from './mediaLibrary.ts'

export { ApiError } from './http.ts'

export type TechnicalFileCategory = 'PHOTO' | 'VIDEO' | 'DOCUMENT'

export interface ExactDuplicateFilters {
  query?: string
  sourceIds?: number[]
  presentOnly?: boolean
  fileCategories: TechnicalFileCategory[]
  extensions: string[]
}

export interface ExactDuplicateFilterMatch {
  matchingOccurrenceCount: number
  matchingExtensions: string[]
}

export interface ExactDuplicateGroupSummary {
  digestHex: string
  sizeBytes: number
  contentRecordCount: number
  redundantContentRecordCount: number
  presentOccurrenceCount: number
  missingOccurrenceCount: number
  sourceCount: number
  potentialStorageSavingsBytes: number
  filterMatch: ExactDuplicateFilterMatch | null
  representative: MediaLibraryItem | null
}

export interface ExactDuplicateGroupPage {
  groups: ExactDuplicateGroupSummary[]
  nextAfterDigestHex: string | null
}

export interface ExactDuplicateMember {
  contentRecordId: number
  sizeBytes: number
}

export interface ExactDuplicateOccurrence {
  fileEntryId: number
  contentRecordId: number
  membershipId: number
  sourceId: number
  sourceName: string
  relativePath: string
  presenceStatus: 'PRESENT' | 'MISSING'
  applicabilityStatus: 'ACTIVE' | 'RETIRED'
  extension: string | null
  fileCategory: TechnicalFileCategory | null
  matchesFilter: boolean
  absolutePath: string | null
  physicalActionsAvailable: boolean
  physicalActionsUnavailableReason: string | null
}

export interface ExactDuplicateGroupDetail
  extends Omit<ExactDuplicateGroupSummary, 'filterMatch'> {
  members: ExactDuplicateMember[]
  occurrences: ExactDuplicateOccurrence[]
}

export interface ExactDuplicateFilterOption {
  extension: string
  fileCategory: TechnicalFileCategory | null
  exactDuplicateGroupCount: number
  retainedOccurrenceCount: number
}

export interface ExactDuplicateFilterOptions {
  extensions: ExactDuplicateFilterOption[]
}

export type CleanupPreflightStatus = 'READY' | 'BLOCKED'

export type CleanupPreflightReason =
  | 'GROUP_CHANGED'
  | 'KEEPER_UNAVAILABLE'
  | 'CANDIDATE_SET_CHANGED'
  | 'AUTHORITY_UNAVAILABLE'
  | 'AUTHORITY_CHANGED'
  | 'FILESYSTEM_CHANGED'
  | 'UNSAFE_PATH'
  | 'HASH_MISMATCH'
  | 'IO_UNAVAILABLE'

export interface CleanupPreflightRequest {
  keeperFileEntryId: number
  candidateFileEntryIds: number[]
}

export interface CleanupPreflightFileResult {
  fileEntryId: number
  status: CleanupPreflightStatus
  reason: CleanupPreflightReason | null
}

export interface CleanupPreflightResponse {
  checkedAtMs?: number
  digestHex: string
  status: CleanupPreflightStatus
  reason: CleanupPreflightReason | null
  sizeBytes: number | null
  candidateCount: number
  estimatedSavingsBytes: number | null
  keeper: CleanupPreflightFileResult
  candidates: CleanupPreflightFileResult[]
}

export async function checkExactDuplicateCleanupSafety(
  digestHex: string,
  request: CleanupPreflightRequest,
  signal?: AbortSignal,
): Promise<CleanupPreflightResponse> {
  const completion = await runCatalogOperation<CleanupPreflightResponse>({
    kind: 'CLEANUP_PREFLIGHT', digestHex,
    preflight: { keeperFileEntryId: request.keeperFileEntryId, candidateFileEntryIds: request.candidateFileEntryIds },
  }, signal)
  return { ...completion.result, checkedAtMs: completion.completedAtMs }
}

const supportedCategories = new Set<TechnicalFileCategory>([
  'PHOTO',
  'VIDEO',
  'DOCUMENT',
])

function uniqueSorted(values: string[]): string[] {
  return [...new Set(values)].sort()
}

export function canonicalizeExactDuplicateFilters(
  filters: ExactDuplicateFilters,
): ExactDuplicateFilters {
  return {
    query: filters.query?.trim() ?? '',
    sourceIds: [...new Set(filters.sourceIds)].sort((a, b) => a - b),
    presentOnly: filters.presentOnly === true,
    fileCategories: uniqueSorted(filters.fileCategories).filter(
      (category): category is TechnicalFileCategory =>
        supportedCategories.has(category as TechnicalFileCategory),
    ),
    extensions: uniqueSorted(
      filters.extensions.map((extension) => extension.toUpperCase()),
    ),
  }
}

export function parseExactDuplicateFilters(
  parameters: URLSearchParams,
): ExactDuplicateFilters {
  const fileCategories = parameters
    .getAll('fileCategory')
    .map((category) => category.toUpperCase())
    .filter((category): category is TechnicalFileCategory =>
      supportedCategories.has(category as TechnicalFileCategory),
    )
  const extensions = parameters
    .getAll('extension')
    .map((extension) => extension.toUpperCase())

  return canonicalizeExactDuplicateFilters({
    fileCategories, extensions,
    query: parameters.get('q') ?? '',
    sourceIds: parameters.getAll('sourceId').map(Number).filter((id) => Number.isSafeInteger(id) && id > 0),
    presentOnly: parameters.get('presentOnly') === 'true',
  })
}

export function exactDuplicateFilterParameters(
  filters: ExactDuplicateFilters,
): URLSearchParams {
  const parameters = new URLSearchParams()
  const canonical = canonicalizeExactDuplicateFilters(filters)
  if (canonical.query) parameters.set('q', canonical.query)
  canonical.sourceIds?.forEach((id) => parameters.append('sourceId', String(id)))
  if (canonical.presentOnly) parameters.set('presentOnly', 'true')
  canonical.fileCategories.forEach((category) =>
    parameters.append('fileCategory', category),
  )
  canonical.extensions.forEach((extension) =>
    parameters.append('extension', extension),
  )
  return parameters
}

export function exactDuplicateFilterSearch(
  filters: ExactDuplicateFilters,
): string {
  const query = exactDuplicateFilterParameters(filters).toString()
  return query ? `?${query}` : ''
}

export function exactDuplicateFilterKey(filters: ExactDuplicateFilters): string {
  return exactDuplicateFilterParameters(filters).toString()
}

export function hasExactDuplicateFilters(
  filters: ExactDuplicateFilters,
): boolean {
  return hasDuplicatePathFilters(filters) || Boolean(filters.presentOnly)
}

export function hasDuplicatePathFilters(filters: ExactDuplicateFilters): boolean {
  return filters.fileCategories.length > 0 || filters.extensions.length > 0
    || Boolean(filters.query?.trim() || filters.sourceIds?.length)
}

async function getJson<T>(url: string): Promise<T> {
  return requestJson<T>(url, {
    headers: { Accept: 'application/json' },
  })
}

export function getExactDuplicateGroups(
  filters: ExactDuplicateFilters,
  afterDigestHex?: string,
): Promise<ExactDuplicateGroupPage> {
  const parameters = exactDuplicateFilterParameters(filters)
  parameters.set('limit', '50')
  if (afterDigestHex) {
    parameters.set('afterDigestHex', afterDigestHex)
  }

  return getJson<ExactDuplicateGroupPage>(
    `/api/exact-duplicate-groups?${parameters.toString()}`,
  )
}

export function getExactDuplicateGroup(
  digestHex: string,
  filters: ExactDuplicateFilters,
  signal?: AbortSignal,
): Promise<ExactDuplicateGroupDetail> {
  const query = exactDuplicateFilterParameters(filters).toString()
  return requestJson<ExactDuplicateGroupDetail>(
    `/api/exact-duplicate-groups/${encodeURIComponent(digestHex)}${query ? `?${query}` : ''}`,
    { headers: { Accept: 'application/json' }, signal },
  )
}

export function getExactDuplicateFilterOptions(): Promise<ExactDuplicateFilterOptions> {
  return getJson<ExactDuplicateFilterOptions>(
    '/api/exact-duplicate-groups/filter-options',
  )
}
