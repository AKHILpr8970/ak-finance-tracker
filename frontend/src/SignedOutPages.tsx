import { useState } from 'react'
import { ApiError, createAdmin, login } from './api'
import { Field, Form } from './Form'
import { LoginArt } from './LoginArt'

export function SetupPage({ onDone }: { onDone: () => Promise<void> }) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [repeat, setRepeat] = useState('')

  async function submit() {
    if (password !== repeat) throw new Error('The two passwords are different.')
    await createAdmin(username, password)
    await login(username, password)
    await onDone()
  }

  return (
    <main className="card">
      <h1>AK finance tracker</h1>
      <p>Create the admin account. This page appears only once.</p>
      <Form submitLabel="Create admin account" onSubmit={submit}>
        <Field label="Username" value={username} onChange={setUsername} autoComplete="username" />
        <Field
          label="Password"
          type="password"
          value={password}
          onChange={setPassword}
          autoComplete="new-password"
          hint="At least 10 characters"
        />
        <Field
          label="Repeat password"
          type="password"
          value={repeat}
          onChange={setRepeat}
          autoComplete="new-password"
        />
      </Form>
    </main>
  )
}

type LoginProps = { demo: boolean; notice: string; onDone: () => Promise<void> }

export function LoginPage({ demo, notice, onDone }: LoginProps) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')

  async function submit() {
    try {
      await login(username, password)
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) {
        throw new Error('Wrong username or password, or the account is switched off.')
      }
      throw e
    }
    await onDone()
  }

  return (
    <main className="login">
      <LoginArt />
      <div>
        <p className="app-name">AK finance tracker</p>
        <h1>Login</h1>
        {notice && <p className="notice">{notice}</p>}
        {demo && (
          <p className="notice">
            Demo with invented data. Sign in as <strong>demo</strong> with the password{' '}
            <strong>demo-password</strong>.
          </p>
        )}
        <Form submitLabel="Login" onSubmit={submit}>
          <Field label="Username" value={username} onChange={setUsername} autoComplete="username" />
          <Field
            label="Password"
            type="password"
            value={password}
            onChange={setPassword}
            autoComplete="current-password"
          />
        </Form>
      </div>
    </main>
  )
}
