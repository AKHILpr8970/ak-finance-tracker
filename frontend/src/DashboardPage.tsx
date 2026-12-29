import { useCallback, useState } from 'react'
import { Link } from 'react-router'
import {
  getDashboard,
  getExpenses,
  type Dashboard,
  type Expense,
  type Part,
  type Period,
} from './api'
import { ColumnChart, type Series } from './ColumnChart'
import {
  formatAmount,
  formatDate,
  formatDay,
  formatMonth,
  periodName,
  shiftPeriod,
  today,
  total,
} from './format'
import { Messages, useLoaded } from './shared'

const PERIODS: { value: Period; label: string }[] = [
  { value: 'DAY', label: 'Day' },
  { value: 'MONTH', label: 'Month' },
  { value: 'QUARTER', label: 'Quarter' },
  { value: 'YEAR', label: 'Year' },
]

const INCOME_COLOR = '#257de0'
const EXPENSE_COLOR = '#f47230'

type Loaded = { period: Period; date: string; dashboard: Dashboard; dayExpenses: Expense[] }

export function DashboardPage() {
  const [period, setPeriod] = useState<Period>('MONTH')
  const [date, setDate] = useState(today())

  const load = useCallback(async (): Promise<Loaded> => {
    const [dashboard, dayExpenses] = await Promise.all([
      getDashboard(period, date),
      period === 'DAY' ? getExpenses({ from: date, to: date, categoryId: '', search: '' }) : [],
    ])
    return { period, date, dashboard, dayExpenses }
  }, [period, date])
  const { data, error } = useLoaded<Loaded | null>(load, null)

  const current = data?.period === period && data.date === date
  const next = shiftPeriod(period, date, 1)

  return (
    <section>
      <h1>Dashboard</h1>
      <div className="period">
        <div className="switch" role="group" aria-label="Period">
          {PERIODS.map(({ value, label }) => (
            <button
              key={value}
              type="button"
              className={value === period ? '' : 'secondary'}
              aria-pressed={value === period}
              onClick={() => setPeriod(value)}
            >
              {label}
            </button>
          ))}
        </div>
        <button
          type="button"
          className="secondary"
          aria-label="Previous"
          onClick={() => setDate(shiftPeriod(period, date, -1))}
        >
          ‹
        </button>
        <strong className="period-name">{periodName(period, date)}</strong>
        <button
          type="button"
          className="secondary"
          aria-label="Next"
          disabled={next > today()}
          onClick={() => setDate(next)}
        >
          ›
        </button>
        <button
          type="button"
          className="secondary"
          disabled={date === today()}
          onClick={() => setDate(today())}
        >
          Today
        </button>
      </div>

      <Messages message="" error={error} />
      {/* While new numbers load, the old ones stay in place, dimmed. After an error they go away. */}
      {data && (current || !error) && (
        <div style={{ opacity: current ? 1 : 0.5 }}>
          <Totals dashboard={data.dashboard} />
          {data.period === 'DAY' ? (
            <DayExpenses expenses={data.dayExpenses} />
          ) : (
            <OverTime period={data.period} parts={data.dashboard.parts} />
          )}
          <Categories dashboard={data.dashboard} />
        </div>
      )}
    </section>
  )
}

function Totals({ dashboard }: { dashboard: Dashboard }) {
  return (
    <dl className="tiles">
      <div>
        <dt>Income</dt>
        <dd>{formatAmount(dashboard.income)}</dd>
      </div>
      <div>
        <dt>Additional credits</dt>
        <dd>{formatAmount(dashboard.credits)}</dd>
      </div>
      <div>
        <dt>Expenses</dt>
        <dd>{formatAmount(dashboard.expenses)}</dd>
      </div>
      <div>
        <dt>Balance</dt>
        <dd>{formatAmount(dashboard.balance)}</dd>
      </div>
    </dl>
  )
}

function DayExpenses({ expenses }: { expenses: Expense[] }) {
  return (
    <div className="panel">
      <h2>Expenses on this day</h2>
      {expenses.length === 0 ? (
        <NoExpenses />
      ) : (
        <table>
          <thead>
            <tr>
              <th>Description</th>
              <th>Category</th>
              <th className="amount">Amount</th>
            </tr>
          </thead>
          <tbody>
            {expenses.map((expense) => (
              <tr key={expense.id}>
                <td>{expense.description}</td>
                <td>{expense.categoryName}</td>
                <td className="amount">{formatAmount(expense.amount)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  )
}

function NoExpenses() {
  return (
    <p>
      No expenses in this period. <Link to="/expenses">Add an expense</Link>
    </p>
  )
}

function OverTime({ period, parts }: { period: Period; parts: Part[] }) {
  const byDay = period === 'MONTH'
  const title = byDay ? 'Expenses by day' : 'Income and expenses by month'
  const expenses: Series = {
    name: 'Expenses',
    color: EXPENSE_COLOR,
    values: parts.map((part) => part.expenses),
  }
  // A salary on one day would flatten every daily expense, so the daily chart leaves income out
  const series = byDay
    ? [expenses]
    : [{ name: 'Income', color: INCOME_COLOR, values: parts.map((part) => part.income) }, expenses]
  const longName = (part: Part) =>
    byDay ? formatDate(part.start) : periodName('MONTH', part.start)
  const rows = byDay ? parts.filter((part) => part.income > 0 || part.credits > 0 || part.expenses > 0) : parts

  return (
    <div className="panel">
      <h2>{title}</h2>
      <ColumnChart
        key={period + parts[0].start}
        title={title}
        labels={parts.map((part) => (byDay ? formatDay(part.start) : formatMonth(part.start)))}
        longLabels={parts.map(longName)}
        series={series}
      />
      {period === 'YEAR' && <TotalsTable heading="Quarter" rows={quarters(parts)} />}
      <details>
        <summary>Show as a table</summary>
        <TotalsTable
          heading={byDay ? 'Day' : 'Month'}
          rows={rows.map((part) => ({ ...part, name: longName(part) }))}
        />
      </details>
    </div>
  )
}

type TotalsRow = { name: string; income: number; credits: number; expenses: number }

function quarters(months: Part[]): TotalsRow[] {
  return [0, 1, 2, 3].map((quarter) => {
    const own = months.slice(quarter * 3, quarter * 3 + 3)
    return {
      name: periodName('QUARTER', own[0].start),
      income: total(own.map((month) => ({ amount: month.income }))),
      credits: total(own.map((month) => ({ amount: month.credits }))),
      expenses: total(own.map((month) => ({ amount: month.expenses }))),
    }
  })
}

function TotalsTable({ heading, rows }: { heading: string; rows: TotalsRow[] }) {
  return (
    <table>
      <thead>
        <tr>
          <th>{heading}</th>
          <th className="amount">Income</th>
          <th className="amount">Additional credits</th>
          <th className="amount">Expenses</th>
          <th className="amount">Balance</th>
        </tr>
      </thead>
      <tbody>
        {rows.map((row) => (
          <tr key={row.name}>
            <td>{row.name}</td>
            <td className="amount">{formatAmount(row.income)}</td>
            <td className="amount">{formatAmount(row.credits)}</td>
            <td className="amount">{formatAmount(row.expenses)}</td>
            <td className="amount">
              {formatAmount(total([{ amount: row.income }, { amount: row.credits }, { amount: -row.expenses }]))}
            </td>
          </tr>
        ))}
        {rows.length === 0 && (
          <tr>
            <td colSpan={5}>Nothing in this period.</td>
          </tr>
        )}
      </tbody>
    </table>
  )
}

function Categories({ dashboard }: { dashboard: Dashboard }) {
  const { categories, expenses } = dashboard
  return (
    <div className="panel">
      <h2>Expenses by category</h2>
      {categories.length === 0 ? (
        <NoExpenses />
      ) : (
        <table className="bars">
          <thead>
            <tr>
              <th>Category</th>
              <th aria-hidden="true" />
              <th className="amount">Amount</th>
              <th className="amount">Share</th>
            </tr>
          </thead>
          <tbody>
            {categories.map((category) => (
              <tr key={category.name}>
                <td>{category.name}</td>
                <td className="bar" aria-hidden="true">
                  <span
                    style={{
                      width: `${(category.amount / categories[0].amount) * 100}%`,
                      background: EXPENSE_COLOR,
                    }}
                  />
                </td>
                <td className="amount">{formatAmount(category.amount)}</td>
                <td className="amount">{((category.amount / expenses) * 100).toFixed(1)}%</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  )
}
