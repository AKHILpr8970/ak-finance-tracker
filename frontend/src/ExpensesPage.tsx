import { useCallback, useState } from 'react'
import {
  createExpense,
  deleteExpense,
  getCategories,
  getExpenses,
  updateExpense,
  type Category,
  type Expense,
} from './api'
import { Field, Form } from './Form'
import { formatAmount, formatDate, monthRange, today, total } from './format'
import { errorText, Messages, MonthPicker, RowActions, useLoaded } from './shared'

export function ExpensesPage() {
  const [month, setMonth] = useState(today().slice(0, 7))
  const [categoryId, setCategoryId] = useState('')
  const [search, setSearch] = useState('')
  const [editing, setEditing] = useState<Expense | null>(null)
  const [message, setMessage] = useState('')
  const [actionError, setActionError] = useState('')

  const categories = useLoaded(getCategories, [] as Category[])
  const load = useCallback(
    () => getExpenses({ ...monthRange(month), categoryId, search }),
    [month, categoryId, search],
  )
  const expenses = useLoaded(load, [] as Expense[])

  async function saved(text: string) {
    setEditing(null)
    setActionError('')
    setMessage(text)
    await expenses.reload()
  }

  async function remove(expense: Expense) {
    if (!window.confirm(`Delete "${expense.description}", ${formatAmount(expense.amount)}?`)) return
    try {
      await deleteExpense(expense.id)
      await saved('The expense was deleted.')
    } catch (e) {
      setMessage('')
      setActionError(errorText(e))
    }
  }

  return (
    <section>
      <h1>Expenses</h1>
      <Messages message={message} error={actionError || expenses.error || categories.error} />

      <ExpenseForm
        key={editing?.id ?? 'new'}
        categories={categories.data}
        expense={editing}
        onSaved={saved}
        onCancel={() => setEditing(null)}
      />

      <div className="filters">
        <MonthPicker month={month} onChange={setMonth} />
        <label>
          Category
          <select value={categoryId} onChange={(event) => setCategoryId(event.target.value)}>
            <option value="">All categories</option>
            {categories.data.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </select>
        </label>
        <label>
          Search descriptions
          <input type="search" value={search} onChange={(event) => setSearch(event.target.value)} />
        </label>
      </div>

      <table>
        <thead>
          <tr>
            <th>Date</th>
            <th>Description</th>
            <th>Category</th>
            <th className="amount">Amount</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          {expenses.data.map((expense) => (
            <tr key={expense.id}>
              <td>{formatDate(expense.spentOn)}</td>
              <td>{expense.description}</td>
              <td>{expense.categoryName}</td>
              <td className="amount">{formatAmount(expense.amount)}</td>
              <td>
                <RowActions
                  name={expense.description}
                  onEdit={() => {
                    setMessage('')
                    setEditing(expense)
                    window.scrollTo({ top: 0 })
                  }}
                  onDelete={() => remove(expense)}
                />
              </td>
            </tr>
          ))}
          {expenses.data.length === 0 && (
            <tr>
              <td colSpan={5}>No expenses match.</td>
            </tr>
          )}
        </tbody>
        <tfoot>
          <tr>
            <th colSpan={3}>Total</th>
            <th className="amount">{formatAmount(total(expenses.data))}</th>
            <th />
          </tr>
        </tfoot>
      </table>
    </section>
  )
}

type ExpenseFormProps = {
  categories: Category[]
  expense: Expense | null
  onSaved: (message: string) => Promise<void>
  onCancel: () => void
}

function ExpenseForm({ categories, expense, onSaved, onCancel }: ExpenseFormProps) {
  const [spentOn, setSpentOn] = useState(expense?.spentOn ?? today())
  const [description, setDescription] = useState(expense?.description ?? '')
  const [amount, setAmount] = useState(expense ? String(expense.amount) : '')
  const [categoryId, setCategoryId] = useState(expense ? String(expense.categoryId) : '')

  async function submit() {
    const input = { spentOn, description, amount, categoryId: Number(categoryId) }
    if (expense) {
      await updateExpense(expense.id, input)
      await onSaved('The expense was changed.')
    } else {
      await createExpense(input)
      // Keep the date and category, which are often the same for the next one
      setDescription('')
      setAmount('')
      await onSaved('The expense was added.')
    }
  }

  return (
    <div className="card wide">
      <h2>{expense ? 'Edit expense' : 'Add an expense'}</h2>
      <Form submitLabel={expense ? 'Save changes' : 'Add expense'} onSubmit={submit}>
        <div className="fields">
          <Field label="Date" type="date" value={spentOn} onChange={setSpentOn} max={today()} />
          <Field label="Description" value={description} onChange={setDescription} />
          <Field label="Amount (₹)" type="number" value={amount} onChange={setAmount} />
          <label>
            Category
            <select
              value={categoryId}
              onChange={(event) => setCategoryId(event.target.value)}
              required
            >
              <option value="">Choose…</option>
              {categories.map((category) => (
                <option key={category.id} value={category.id}>
                  {category.name}
                </option>
              ))}
            </select>
          </label>
        </div>
      </Form>
      {expense && (
        <button type="button" className="secondary" onClick={onCancel}>
          Cancel
        </button>
      )}
    </div>
  )
}
