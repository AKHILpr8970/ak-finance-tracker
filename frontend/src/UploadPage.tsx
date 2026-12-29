import { useState } from 'react'
import { Link } from 'react-router'
import {
  getCategories,
  readStatement,
  saveStatement,
  type Category,
  type EntryType,
  type Suggestion,
} from './api'
import { Form } from './Form'
import { formatAmount, today, total } from './format'
import { errorText, Messages, useLoaded } from './shared'

/** A suggested entry while the user checks it. Date and amount are text, as typed. */
type Row = Omit<Suggestion, 'date' | 'amount'> & {
  id: number
  chosen: boolean
  date: string
  amount: string
}

const TYPES: { value: EntryType; label: string }[] = [
  { value: 'EXPENSE', label: 'Expense' },
  { value: 'INCOME', label: 'Income' },
  { value: 'CREDIT', label: 'Additional credit' },
]

export function UploadPage() {
  const categories = useLoaded(getCategories, [] as Category[])
  const [file, setFile] = useState<File | null>(null)
  const [password, setPassword] = useState('')
  const [rows, setRows] = useState<Row[] | null>(null)
  const [hardToRead, setHardToRead] = useState(false)
  const [message, setMessage] = useState('')
  const isPdf = file?.name.toLowerCase().endsWith('.pdf') ?? false

  async function read() {
    if (!file) return
    setMessage('')
    const result = await readStatement(file, isPdf ? password : '')
    setHardToRead(result.hardToRead)
    setRows(
      result.rows.map((row, id) => ({
        ...row,
        id,
        chosen: !row.alreadySaved,
        date: row.date ?? '',
        amount: row.amount === null ? '' : row.amount.toFixed(2),
      })),
    )
  }

  function finish(text: string) {
    setRows(null)
    setFile(null)
    setPassword('')
    setMessage(text)
  }

  return (
    <section>
      <h1>Upload a statement</h1>
      <Messages message={message} error={categories.error} />
      {rows ? (
        <CheckRows
          rows={rows}
          setRows={setRows}
          hardToRead={hardToRead}
          categories={categories.data}
          onSaved={(count) => finish(`${count} ${count === 1 ? 'entry was' : 'entries were'} saved.`)}
          onCancel={() => finish('')}
        />
      ) : (
        <div className="card wide">
          <p>
            Choose a Federal Bank statement. A PDF is read exactly. A PNG or JPG screenshot also works
            if the text is large and sharp. The file is read on this computer and is not kept.
          </p>
          <Form submitLabel="Read statement" busyLabel="Reading…" onSubmit={read}>
            <label>
              Statement
              <input
                type="file"
                accept=".pdf,.png,.jpg,.jpeg"
                required
                onChange={(event) => setFile(event.target.files?.[0] ?? null)}
              />
            </label>
            {isPdf && (
              <label>
                PDF password
                <input
                  type="password"
                  autoComplete="off"
                  value={password}
                  onChange={(event) => setPassword(event.target.value)}
                />
                <small>Only if the PDF asks for one. It is not kept.</small>
              </label>
            )}
          </Form>
        </div>
      )}
      {message && (
        <p>
          See them on the <Link to="/">Dashboard</Link>.
        </p>
      )}
    </section>
  )
}

type CheckRowsProps = {
  rows: Row[]
  setRows: (rows: Row[]) => void
  hardToRead: boolean
  categories: Category[]
  onSaved: (count: number) => void
  onCancel: () => void
}

function CheckRows({ rows, setRows, hardToRead, categories, onSaved, onCancel }: CheckRowsProps) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const chosen = rows.filter((row) => row.chosen)
  const doubts = chosen.filter((row) => row.checkDate || row.checkAmount).length
  const saved = rows.filter((row) => row.alreadySaved).length
  const sum = (type: EntryType) =>
    formatAmount(
      total(chosen.filter((r) => r.type === type).map((r) => ({ amount: Number(r.amount) || 0 }))),
    )

  const change = (id: number, values: Partial<Row>) =>
    setRows(rows.map((row) => (row.id === id ? { ...row, ...values } : row)))

  async function save() {
    setError('')
    const incomplete = chosen.findIndex(
      (row) => !row.date || !row.amount || (row.type === 'EXPENSE' && !row.categoryId),
    )
    if (incomplete >= 0) {
      setError(`Row ${chosen[incomplete].id + 1} needs a date, an amount and, for an expense, a category.`)
      return
    }
    setBusy(true)
    try {
      await saveStatement(
        chosen.map(({ type, date, description, amount, categoryId, bankRef }) => ({
          type,
          date,
          description,
          amount,
          categoryId: type === 'EXPENSE' ? categoryId : null,
          bankRef,
        })),
      )
      onSaved(chosen.length)
    } catch (e) {
      setError(errorText(e))
      setBusy(false)
    }
  }

  return (
    <>
      <p>
        <strong>{rows.length} transactions were found. Nothing is saved yet.</strong> Check them, untick
        the ones you do not want, then save.
      </p>
      {hardToRead && (
        <p className="warning">
          This picture was hard to read, so rows without a mark can be wrong too. Compare every row, or
          upload the PDF statement instead.
        </p>
      )}
      {doubts > 0 && (
        <p className="warning">
          {doubts} chosen {doubts === 1 ? 'row has' : 'rows have'} a marked date or amount. Compare{' '}
          {doubts === 1 ? 'it' : 'them'} with your statement.
        </p>
      )}
      {saved > 0 && (
        <p>
          {saved} {saved === 1 ? 'row looks' : 'rows look'} already saved, so{' '}
          {saved === 1 ? 'it is' : 'they are'} not ticked.
        </p>
      )}

      <div className="check-table">
        <table>
          <thead>
            <tr>
              <th>Save</th>
              <th>Row</th>
              <th>Date</th>
              <th>Description</th>
              <th>Type</th>
              <th>Category</th>
              <th>Amount (₹)</th>
              <th>Note</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => {
              const name = `row ${row.id + 1}`
              return (
                <tr key={row.id} className={row.chosen ? '' : 'skipped'}>
                  <td>
                    <input
                      type="checkbox"
                      aria-label={`Save ${name}`}
                      checked={row.chosen}
                      onChange={(event) => change(row.id, { chosen: event.target.checked })}
                    />
                  </td>
                  <td>{row.id + 1}</td>
                  <td>
                    <input
                      type="date"
                      aria-label={`Date of ${name}`}
                      className={row.checkDate ? 'doubt' : ''}
                      max={today()}
                      value={row.date}
                      onChange={(event) => change(row.id, { date: event.target.value, checkDate: false })}
                    />
                  </td>
                  <td>
                    <input
                      className="wide"
                      aria-label={`Description of ${name}`}
                      value={row.description}
                      onChange={(event) => change(row.id, { description: event.target.value })}
                    />
                  </td>
                  <td>
                    <select
                      aria-label={`Type of ${name}`}
                      value={row.type}
                      onChange={(event) => change(row.id, { type: event.target.value as EntryType })}
                    >
                      {TYPES.map(({ value, label }) => (
                        <option key={value} value={value}>
                          {label}
                        </option>
                      ))}
                    </select>
                  </td>
                  <td>
                    {row.type === 'EXPENSE' && (
                      <select
                        aria-label={`Category of ${name}`}
                        value={row.categoryId ?? ''}
                        onChange={(event) =>
                          change(row.id, { categoryId: Number(event.target.value) || null })
                        }
                      >
                        <option value="">Choose…</option>
                        {categories.map((category) => (
                          <option key={category.id} value={category.id}>
                            {category.name}
                          </option>
                        ))}
                      </select>
                    )}
                  </td>
                  <td>
                    <input
                      type="number"
                      min="0.01"
                      step="0.01"
                      aria-label={`Amount of ${name}`}
                      className={row.checkAmount ? 'amount doubt' : 'amount'}
                      value={row.amount}
                      onChange={(event) =>
                        change(row.id, { amount: event.target.value, checkAmount: false })
                      }
                    />
                  </td>
                  <td className="note">
                    {row.alreadySaved && 'Already saved? '}
                    {row.checkDate && 'Check the date. '}
                    {row.checkAmount && 'Check the amount.'}
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>

      <p>
        Chosen: expenses {sum('EXPENSE')}, income {sum('INCOME')}, additional credits {sum('CREDIT')}
      </p>
      <Messages message="" error={error} />
      <span className="actions">
        <button type="button" disabled={busy || chosen.length === 0} onClick={save}>
          {busy ? 'Saving…' : `Save ${chosen.length} ${chosen.length === 1 ? 'entry' : 'entries'}`}
        </button>
        <button type="button" className="secondary" disabled={busy} onClick={onCancel}>
          Cancel
        </button>
      </span>
    </>
  )
}
