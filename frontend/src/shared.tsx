import { useCallback, useEffect, useRef, useState } from 'react'

/** Loads data, and loads it again whenever the load function changes or reload is called. */
export function useLoaded<T>(load: () => Promise<T>, initial: T) {
  const [data, setData] = useState(initial)
  const [error, setError] = useState('')
  const latest = useRef(0)

  const reload = useCallback(async () => {
    const request = ++latest.current
    try {
      const result = await load()
      // Ignore an old answer that arrives after a newer one
      if (request !== latest.current) return
      setData(result)
      setError('')
    } catch (e) {
      if (request === latest.current) setError(errorText(e))
    }
  }, [load])

  useEffect(() => {
    void reload()
  }, [reload])

  return { data, error, reload }
}

export const errorText = (e: unknown) => (e instanceof Error ? e.message : 'Something went wrong.')

export function Messages({ message, error }: { message: string; error: string }) {
  return (
    <>
      {message && (
        <p className="notice" role="status">
          {message}
        </p>
      )}
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
    </>
  )
}

export function MonthPicker({ month, onChange }: { month: string; onChange: (month: string) => void }) {
  return (
    <div className="month">
      <label>
        Month
        <input type="month" value={month} onChange={(event) => onChange(event.target.value)} />
      </label>
      <button type="button" className="secondary" disabled={!month} onClick={() => onChange('')}>
        All months
      </button>
    </div>
  )
}

type RowActionsProps = { name: string; onEdit: () => void; onDelete: () => void; deleteLabel?: string }

export function RowActions({ name, onEdit, onDelete, deleteLabel = 'Delete' }: RowActionsProps) {
  return (
    <span className="actions">
      <button type="button" className="secondary" aria-label={`Edit ${name}`} onClick={onEdit}>
        Edit
      </button>
      <button
        type="button"
        className="secondary"
        aria-label={`${deleteLabel} ${name}`}
        onClick={onDelete}
      >
        {deleteLabel}
      </button>
    </span>
  )
}
