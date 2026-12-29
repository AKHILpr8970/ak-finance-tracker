import { useState, type FormEvent, type ReactNode } from 'react'

type FormProps = {
  submitLabel: string
  busyLabel?: string
  onSubmit: () => Promise<unknown>
  children: ReactNode
}

/** A form that shows the error message when saving fails. */
export function Form({ submitLabel, busyLabel, onSubmit, children }: FormProps) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError('')
    setBusy(true)
    try {
      await onSubmit()
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Something went wrong.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit}>
      {children}
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      <button type="submit" disabled={busy}>
        {busy && busyLabel ? busyLabel : submitLabel}
      </button>
    </form>
  )
}

type FieldProps = {
  label: string
  value: string
  onChange: (value: string) => void
  type?: 'text' | 'password' | 'number' | 'date'
  max?: string
  autoComplete?: string
  hint?: string
}

export function Field({ label, value, onChange, type = 'text', autoComplete = 'off', hint, max }: FieldProps) {
  return (
    <label>
      {label}
      <input
        type={type}
        value={value}
        autoComplete={autoComplete}
        max={max}
        {...(type === 'number' ? { min: '0.01', step: '0.01' } : {})}
        onChange={(event) => onChange(event.target.value)}
        required
      />
      {hint && <small>{hint}</small>}
    </label>
  )
}
