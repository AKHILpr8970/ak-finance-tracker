import { useCallback, useState } from 'react'
import {
  createIncome,
  deleteIncome,
  getIncomes,
  getRepeatingIncomes,
  stopRepeatingIncome,
  updateIncome,
  updateRepeatingIncome,
  type Income,
  type IncomeKind,
  type RepeatingIncome,
} from './api'
import { Field, Form } from './Form'
import { formatAmount, formatDate, monthRange, today, total } from './format'
import { errorText, Messages, MonthPicker, RowActions, useLoaded } from './shared'

type Editing =
  | { kind: 'new' }
  | { kind: 'income'; income: Income }
  | { kind: 'repeating'; income: RepeatingIncome }

export function IncomePage() {
  const [month, setMonth] = useState(today().slice(0, 7))
  const [editing, setEditing] = useState<Editing>({ kind: 'new' })
  const [message, setMessage] = useState('')
  const [actionError, setActionError] = useState('')

  const load = useCallback(() => getIncomes(monthRange(month)), [month])
  const incomes = useLoaded(load, [] as Income[])
  const repeating = useLoaded(getRepeatingIncomes, [] as RepeatingIncome[])

  function edit(next: Editing) {
    setMessage('')
    setEditing(next)
    window.scrollTo({ top: 0 })
  }

  async function saved(text: string) {
    setEditing({ kind: 'new' })
    setActionError('')
    setMessage(text)
    await Promise.all([incomes.reload(), repeating.reload()])
  }

  async function remove(question: string, action: () => Promise<unknown>, done: string) {
    if (!window.confirm(question)) return
    try {
      await action()
      await saved(done)
    } catch (e) {
      setMessage('')
      setActionError(errorText(e))
    }
  }

  return (
    <section>
      <h1>Income</h1>
      <Messages message={message} error={actionError || incomes.error || repeating.error} />

      <IncomeForm
        key={editing.kind === 'new' ? 'new' : `${editing.kind}-${editing.income.id}`}
        editing={editing}
        onSaved={saved}
        onCancel={() => setEditing({ kind: 'new' })}
      />

      <div className="filters">
        <MonthPicker month={month} onChange={setMonth} />
      </div>

      <table>
        <thead>
          <tr>
            <th>Date</th>
            <th>Description</th>
            <th>Type</th>
            <th className="amount">Amount</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          {incomes.data.map((income) => (
            <tr key={income.id}>
              <td>{formatDate(income.receivedOn)}</td>
              <td>{income.description}</td>
              <td>{income.kind === 'CREDIT' ? 'Additional credit' : 'Income'}</td>
              <td className="amount">{formatAmount(income.amount)}</td>
              <td>
                <RowActions
                  name={income.description}
                  onEdit={() => edit({ kind: 'income', income })}
                  onDelete={() =>
                    remove(
                      `Delete "${income.description}", ${formatAmount(income.amount)}?`,
                      () => deleteIncome(income.id),
                      'The income was deleted.',
                    )
                  }
                />
              </td>
            </tr>
          ))}
          {incomes.data.length === 0 && (
            <tr>
              <td colSpan={5}>No income in this period.</td>
            </tr>
          )}
        </tbody>
        <tfoot>
          <tr>
            <th colSpan={3}>Total</th>
            <th className="amount">{formatAmount(total(incomes.data))}</th>
            <th />
          </tr>
        </tfoot>
      </table>

      {repeating.data.length > 0 && (
        <>
          <h2 className="spaced">Repeats every month</h2>
          <table>
            <thead>
              <tr>
                <th>Description</th>
                <th>Next added on</th>
                <th className="amount">Amount</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {repeating.data.map((income) => (
                <tr key={income.id}>
                  <td>{income.description}</td>
                  <td>{formatDate(income.nextOn)}</td>
                  <td className="amount">{formatAmount(income.amount)}</td>
                  <td>
                    <RowActions
                      name={`monthly ${income.description}`}
                      deleteLabel="Stop"
                      onEdit={() => edit({ kind: 'repeating', income })}
                      onDelete={() =>
                        remove(
                          `Stop adding "${income.description}" every month? Income already added stays.`,
                          () => stopRepeatingIncome(income.id),
                          `${income.description} no longer repeats.`,
                        )
                      }
                    />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}
    </section>
  )
}

type IncomeFormProps = {
  editing: Editing
  onSaved: (message: string) => Promise<void>
  onCancel: () => void
}

function IncomeForm({ editing, onSaved, onCancel }: IncomeFormProps) {
  const old = editing.kind === 'new' ? null : editing.income
  const [receivedOn, setReceivedOn] = useState(
    editing.kind === 'income' ? editing.income.receivedOn : today(),
  )
  const [description, setDescription] = useState(old?.description ?? '')
  const [amount, setAmount] = useState(old ? String(old.amount) : '')
  const [kind, setKind] = useState<IncomeKind>(
    editing.kind === 'income' ? editing.income.kind : 'INCOME',
  )
  const [monthly, setMonthly] = useState(false)

  const repeats = monthly && kind === 'INCOME'

  async function submit() {
    if (editing.kind === 'income') {
      await updateIncome(editing.income.id, { receivedOn, description, amount, kind })
      await onSaved('The income was changed.')
    } else if (editing.kind === 'repeating') {
      await updateRepeatingIncome(editing.income.id, { description, amount })
      await onSaved('The coming months were changed. Income already added stays the same.')
    } else {
      await createIncome({ receivedOn, description, amount, kind, monthly: repeats })
      setDescription('')
      setAmount('')
      setMonthly(false)
      await onSaved(repeats ? 'The income was added and repeats every month.' : 'The income was added.')
    }
  }

  const title = {
    new: 'Add income',
    income: 'Edit income',
    repeating: 'Edit the coming months',
  }[editing.kind]

  return (
    <div className="card wide">
      <h2>{title}</h2>
      <Form submitLabel={old ? 'Save changes' : 'Add income'} onSubmit={submit}>
        <div className="fields">
          {editing.kind !== 'repeating' && (
            <Field
              label="Date"
              type="date"
              value={receivedOn}
              onChange={setReceivedOn}
              max={today()}
            />
          )}
          <Field label="Description" value={description} onChange={setDescription} />
          <Field label="Amount (₹)" type="number" value={amount} onChange={setAmount} />
          {editing.kind !== 'repeating' && (
            <label>
              Type
              <select value={kind} onChange={(event) => setKind(event.target.value as IncomeKind)}>
                <option value="INCOME">Income</option>
                <option value="CREDIT">Additional credit</option>
              </select>
              <small>Use additional credit for money from other people</small>
            </label>
          )}
        </div>
        {editing.kind === 'new' && kind === 'INCOME' && (
          <label className="check">
            <input
              type="checkbox"
              checked={monthly}
              onChange={(event) => setMonthly(event.target.checked)}
            />
            Add this again every month on the same day, for example a salary
          </label>
        )}
      </Form>
      {old && (
        <button type="button" className="secondary" onClick={onCancel}>
          Cancel
        </button>
      )}
    </div>
  )
}
