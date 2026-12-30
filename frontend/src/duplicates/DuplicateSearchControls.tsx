import { useEffect, useState } from 'react'
import type { ExactDuplicateFilters } from '../api/exactDuplicates.ts'
import { getSources, type Source } from '../api/sources.ts'

interface Props {
  filters: ExactDuplicateFilters
  onChange: (filters: ExactDuplicateFilters) => void
}

export function DuplicateSearchControls({ filters, onChange }: Props) {
  const [sources, setSources] = useState<Source[]>([])
  const [failed, setFailed] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const selected = filters.sourceIds ?? []

  useEffect(() => {
    const request = new AbortController()
    getSources(request.signal)
      .then((rows) => { if (!request.signal.aborted) setSources(rows) })
      .catch(() => { if (!request.signal.aborted) setFailed(true) })
    return () => request.abort()
  }, [attempt])

  function toggle(id: number) {
    const sourceIds = selected.includes(id) ? selected.filter((value) => value !== id) : [...selected, id]
    onChange({ ...filters, sourceIds })
  }

  const choices = new Map(sources.map((source) => [source.id, source.name]))
  for (const id of selected) if (!choices.has(id)) choices.set(id, 'Source')

  return (
    <div className="duplicate-search">
      <form role="search" id="duplicate-search-form" key={filters.query} onSubmit={(event) => {
        event.preventDefault()
        const query = String(new FormData(event.currentTarget).get('q') ?? '').trim()
        onChange({ ...filters, query })
      }}>
        <input type="search" name="q" aria-label="Filename or relative folder path"
          placeholder="Filename or relative folder path" maxLength={512} defaultValue={filters.query} />
        <button type="submit">Search</button>
      </form>
      <details>
        <summary>{selected.length ? 'Sources (' + selected.length + ')' : 'All Sources'}</summary>
        {failed && <button type="button" onClick={() => {
          setFailed(false)
          setAttempt(attempt + 1)
        }}>Retry loading Sources</button>}
        {selected.length >= 100 && <p>Up to 100 Sources can be selected.</p>}
        {[...choices].map(([id, name]) => (
          <label key={id}>
            <input type="checkbox" checked={selected.includes(id)}
              disabled={selected.length >= 100 && !selected.includes(id)} onChange={() => toggle(id)} />
            {name} #{id}
          </label>
        ))}
      </details>
      <label>
        <input type="checkbox" checked={Boolean(filters.presentOnly)}
          onChange={(event) => onChange({ ...filters, presentOnly: event.target.checked })} />
        At least two present copies
      </label>
    </div>
  )
}
