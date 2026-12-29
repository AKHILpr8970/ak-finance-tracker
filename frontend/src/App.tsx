import { useCallback, useEffect, useState } from 'react'
import { BrowserRouter, Navigate, NavLink, Route, Routes } from 'react-router'
import { getAuthState, logout, SIGNED_OUT, type AuthState } from './api'
import { CategoriesPage } from './CategoriesPage'
import { DashboardPage } from './DashboardPage'
import { ExpensesPage } from './ExpensesPage'
import { IncomePage } from './IncomePage'
import { PasswordPage } from './PasswordPage'
import { LoginPage, SetupPage } from './SignedOutPages'
import { UploadPage } from './UploadPage'
import { UsersPage } from './UsersPage'

export default function App() {
  const [auth, setAuth] = useState<AuthState | null>(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const refresh = useCallback(async () => {
    try {
      setAuth(await getAuthState())
      setError('')
    } catch (e) {
      setAuth(null)
      setError(e instanceof Error ? e.message : 'Something went wrong.')
    }
  }, [])

  useEffect(() => {
    void refresh()
  }, [refresh])

  useEffect(() => {
    const signedOut = () => {
      setNotice('You have been signed out. Sign in again.')
      void refresh()
    }
    window.addEventListener(SIGNED_OUT, signedOut)
    return () => window.removeEventListener(SIGNED_OUT, signedOut)
  }, [refresh])

  async function passwordChanged() {
    setNotice('Your password was changed. Sign in with the new one.')
    await refresh()
  }

  async function signOut() {
    // If the session has already ended, there is nothing left to sign out of
    await logout().catch(() => undefined)
    setNotice('')
    await refresh()
  }

  if (error) {
    return (
      <main className="card">
        <h1>AK finance tracker</h1>
        <p className="error" role="alert">
          {error}
        </p>
        <button type="button" onClick={refresh}>
          Try again
        </button>
      </main>
    )
  }
  if (!auth) return <p className="loading">Loading…</p>
  if (auth.setupNeeded) return <SetupPage onDone={refresh} />
  if (!auth.user) return <LoginPage demo={auth.demo} notice={notice} onDone={refresh} />

  const { user } = auth
  return (
    <BrowserRouter>
      <header>
        <strong>AK finance tracker</strong>
        {auth.demo && <span className="demo">Demo with invented data</span>}
        {!user.mustChangePassword && (
          <nav>
            <NavLink to="/" end>
              Dashboard
            </NavLink>
            <NavLink to="/upload">Upload</NavLink>
            <NavLink to="/expenses">Expenses</NavLink>
            <NavLink to="/income">Income</NavLink>
            <NavLink to="/categories">Categories</NavLink>
            {user.role === 'ADMIN' && <NavLink to="/users">Users</NavLink>}
            <NavLink to="/password">Change password</NavLink>
          </nav>
        )}
        <span className="who">
          {user.username}
          <button type="button" className="secondary" onClick={signOut}>
            Sign out
          </button>
        </span>
      </header>
      <main className="page">
        {user.mustChangePassword ? (
          <PasswordPage forced onChanged={passwordChanged} />
        ) : (
          <Routes>
            <Route path="/" element={<DashboardPage />} />
            <Route path="/upload" element={<UploadPage />} />
            <Route path="/expenses" element={<ExpensesPage />} />
            <Route path="/income" element={<IncomePage />} />
            <Route path="/categories" element={<CategoriesPage />} />
            {user.role === 'ADMIN' && <Route path="/users" element={<UsersPage />} />}
            <Route path="/password" element={<PasswordPage forced={false} onChanged={passwordChanged} />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        )}
      </main>
    </BrowserRouter>
  )
}
