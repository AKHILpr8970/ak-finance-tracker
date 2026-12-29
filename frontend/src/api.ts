export type Role = 'ADMIN' | 'USER'
export type Me = { username: string; role: Role; mustChangePassword: boolean }
export type AuthState = { setupNeeded: boolean; demo: boolean; user: Me | null }
export type User = Me & { id: number; active: boolean }

export const SIGNED_OUT = 'signed-out'

export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

/** The backend sends this cookie and expects it back as a header on every change. */
function csrfToken() {
  const match = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)
  return match ? decodeURIComponent(match[1]) : ''
}

async function send(method: string, url: string, body?: unknown): Promise<Response> {
  const headers: Record<string, string> = {}
  if (method !== 'GET') headers['X-XSRF-TOKEN'] = csrfToken()
  if (body !== undefined && !(body instanceof URLSearchParams) && !(body instanceof FormData)) {
    headers['Content-Type'] = 'application/json'
    body = JSON.stringify(body)
  }

  let response: Response
  try {
    response = await fetch(url, { method, headers, body: body as BodyInit | undefined })
  } catch {
    throw new ApiError(0, 'The app cannot be reached. Check that the backend is running.')
  }
  if (response.ok) return response

  if (response.status === 401 && !url.startsWith('/api/auth/')) {
    // Tells App to show the sign-in page
    window.dispatchEvent(new Event(SIGNED_OUT))
  }

  const problem = await response.json().catch(() => null)
  const fallback =
    response.status === 401
      ? 'You have been signed out. Sign in again.'
      : response.status >= 500
        ? 'The backend is not running or had a problem. Check the NetBeans output.'
        : 'That did not work. Please try again.'
  throw new ApiError(response.status, problem?.detail ?? fallback)
}

export async function getAuthState(): Promise<AuthState> {
  try {
    return await (await send('GET', '/api/auth/state')).json()
  } catch (error) {
    // The first request after a session was ended is refused; the next one starts fresh
    if (error instanceof ApiError && error.status === 401) {
      return (await send('GET', '/api/auth/state')).json()
    }
    throw error
  }
}

export const createAdmin = (username: string, password: string) =>
  send('POST', '/api/auth/setup', { username, password })

export const login = (username: string, password: string) =>
  send('POST', '/api/auth/login', new URLSearchParams({ username, password }))

export const logout = () => send('POST', '/api/auth/logout')

export const changePassword = (currentPassword: string, newPassword: string) =>
  send('PUT', '/api/account/password', { currentPassword, newPassword })

export const getUsers = async (): Promise<User[]> => (await send('GET', '/api/users')).json()

export const createUser = (username: string, password: string) =>
  send('POST', '/api/users', { username, password })

export const resetPassword = (id: number, password: string) =>
  send('PUT', `/api/users/${id}/password`, { password })

export const setUserActive = (id: number, active: boolean) =>
  send('PUT', `/api/users/${id}/active`, { active })

// Amounts are typed and sent as text, so they are never rounded on the way
export type Category = { id: number; name: string }
export type Expense = {
  id: number
  spentOn: string
  description: string
  amount: number
  categoryId: number
  categoryName: string
}
export type ExpenseInput = { spentOn: string; description: string; amount: string; categoryId: number }
/** CREDIT is money received from other people. It counts in the balance, but not as income. */
export type IncomeKind = 'INCOME' | 'CREDIT'
export type Income = {
  id: number
  receivedOn: string
  description: string
  amount: number
  kind: IncomeKind
}
export type RepeatingIncome = {
  id: number
  description: string
  amount: number
  dayOfMonth: number
  nextOn: string
}

const get = async <T>(url: string, filters: Record<string, string> = {}): Promise<T> => {
  const used = Object.entries(filters).filter(([, value]) => value !== '')
  const query = used.length ? `?${new URLSearchParams(used)}` : ''
  return (await send('GET', url + query)).json()
}

export const getCategories = () => get<Category[]>('/api/categories')
export const createCategory = (name: string) => send('POST', '/api/categories', { name })
export const renameCategory = (id: number, name: string) => send('PUT', `/api/categories/${id}`, { name })
export const deleteCategory = (id: number) => send('DELETE', `/api/categories/${id}`)

export const getExpenses = (filters: { from: string; to: string; categoryId: string; search: string }) =>
  get<Expense[]>('/api/expenses', filters)
export const createExpense = (expense: ExpenseInput) => send('POST', '/api/expenses', expense)
export const updateExpense = (id: number, expense: ExpenseInput) =>
  send('PUT', `/api/expenses/${id}`, expense)
export const deleteExpense = (id: number) => send('DELETE', `/api/expenses/${id}`)

export const getIncomes = (filters: { from: string; to: string }) => get<Income[]>('/api/incomes', filters)
export const createIncome = (income: {
  receivedOn: string
  description: string
  amount: string
  kind: IncomeKind
  monthly: boolean
}) => send('POST', '/api/incomes', income)
export const updateIncome = (
  id: number,
  income: { receivedOn: string; description: string; amount: string; kind: IncomeKind },
) => send('PUT', `/api/incomes/${id}`, income)
export const deleteIncome = (id: number) => send('DELETE', `/api/incomes/${id}`)

export const getRepeatingIncomes = () => get<RepeatingIncome[]>('/api/repeating-incomes')
export const updateRepeatingIncome = (id: number, income: { description: string; amount: string }) =>
  send('PUT', `/api/repeating-incomes/${id}`, income)
export const stopRepeatingIncome = (id: number) => send('DELETE', `/api/repeating-incomes/${id}`)

export type Period = 'DAY' | 'MONTH' | 'QUARTER' | 'YEAR'
export type Part = { start: string; income: number; credits: number; expenses: number }
export type Dashboard = {
  from: string
  to: string
  income: number
  credits: number
  expenses: number
  balance: number
  parts: Part[]
  categories: { name: string; amount: number }[]
}

export const getDashboard = (period: Period, date: string) =>
  get<Dashboard>('/api/dashboard', { period, date })

export type EntryType = 'EXPENSE' | 'INCOME' | 'CREDIT'
/** date and amount are null when they could not be read. */
export type Suggestion = {
  type: EntryType
  date: string | null
  description: string
  amount: number | null
  categoryId: number | null
  bankRef: string | null
  checkDate: boolean
  checkAmount: boolean
  alreadySaved: boolean
}
export type NewEntry = {
  type: EntryType
  date: string
  description: string
  amount: string
  categoryId: number | null
  bankRef: string | null
}

export async function readStatement(file: File, password: string) {
  const form = new FormData()
  form.append('file', file)
  form.append('password', password)
  const response = await send('POST', '/api/statements/read', form)
  return (await response.json()) as { hardToRead: boolean; rows: Suggestion[] }
}

export const saveStatement = (entries: NewEntry[]) => send('POST', '/api/statements/save', entries)
