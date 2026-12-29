import type { Period } from './api'

const rupees = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })
const dates = new Intl.DateTimeFormat('en-IN', { day: '2-digit', month: 'short', year: 'numeric' })

export const formatAmount = (amount: number) => rupees.format(amount)

export function formatDate(isoDate: string) {
  const [year, month, day] = isoDate.split('-').map(Number)
  return dates.format(new Date(year, month - 1, day))
}

/** Adds whole paise, so the total is exact. */
export const total = (rows: { amount: number }[]) =>
  rows.reduce((sum, row) => sum + Math.round(row.amount * 100), 0) / 100

const pad = (n: number) => String(n).padStart(2, '0')

/** Today on this computer, as YYYY-MM-DD. */
export function today() {
  const now = new Date()
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

/** First and last day of a month given as YYYY-MM. An empty month means all dates. */
export function monthRange(month: string) {
  if (!month) return { from: '', to: '' }
  const [year, number] = month.split('-').map(Number)
  return { from: `${month}-01`, to: `${month}-${pad(new Date(year, number, 0).getDate())}` }
}

const toIso = (date: Date) =>
  `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`

const parse = (isoDate: string) => {
  const [year, month, day] = isoDate.split('-').map(Number)
  return new Date(year, month - 1, day)
}

export const formatDay = (isoDate: string) => String(parse(isoDate).getDate())

export const formatMonth = (isoDate: string) =>
  parse(isoDate).toLocaleDateString('en-IN', { month: 'short' })

/** The same kind of period, a number of steps earlier or later. */
export function shiftPeriod(period: Period, isoDate: string, steps: number) {
  const date = parse(isoDate)
  if (period === 'DAY') {
    date.setDate(date.getDate() + steps)
  } else {
    // From the 1st, so that short months are never skipped
    const months = { MONTH: 1, QUARTER: 3, YEAR: 12 }[period]
    date.setDate(1)
    date.setMonth(date.getMonth() + steps * months)
  }
  return toIso(date)
}

export function periodName(period: Period, isoDate: string) {
  const date = parse(isoDate)
  const year = date.getFullYear()
  const quarter = Math.floor(date.getMonth() / 3)
  switch (period) {
    case 'DAY':
      return formatDate(isoDate)
    case 'MONTH':
      return date.toLocaleDateString('en-IN', { month: 'long', year: 'numeric' })
    case 'QUARTER':
      return `Q${quarter + 1} ${year} (${['Jan–Mar', 'Apr–Jun', 'Jul–Sep', 'Oct–Dec'][quarter]})`
    case 'YEAR':
      return String(year)
  }
}
