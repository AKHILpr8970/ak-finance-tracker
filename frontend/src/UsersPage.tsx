import { useCallback, useEffect, useState } from 'react'
import { createUser, getUsers, resetPassword, setUserActive, type User } from './api'
import { Field, Form } from './Form'

export function UsersPage() {
  const [users, setUsers] = useState<User[]>([])
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [resetting, setResetting] = useState<User | null>(null)

  const load = useCallback(async () => {
    try {
      setUsers(await getUsers())
      setError('')
    } catch (e) {
      setError(e instanceof Error ? e.message : 'The users could not be loaded.')
    }
  }, [])

  useEffect(() => {
    void load()
  }, [load])

  async function toggle(user: User) {
    setMessage('')
    try {
      await setUserActive(user.id, !user.active)
      setMessage(`${user.username} is now switched ${user.active ? 'off' : 'on'}.`)
      await load()
    } catch (e) {
      setError(e instanceof Error ? e.message : 'That did not work.')
    }
  }

  return (
    <section>
      <h1>Users</h1>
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
      <table>
        <thead>
          <tr>
            <th>Username</th>
            <th>Role</th>
            <th>Status</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          {users.map((user) => (
            <tr key={user.id}>
              <td>{user.username}</td>
              <td>{user.role === 'ADMIN' ? 'Admin' : 'User'}</td>
              <td>
                {!user.active ? 'Off' : user.mustChangePassword ? 'On, temporary password' : 'On'}
              </td>
              <td>
                {user.role === 'USER' && (
                  <span className="actions">
                    <button type="button" className="secondary" onClick={() => setResetting(user)}>
                      Reset password
                    </button>
                    <button type="button" className="secondary" onClick={() => toggle(user)}>
                      {user.active ? 'Switch off' : 'Switch on'}
                    </button>
                  </span>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      {resetting ? (
        <PasswordForm
          key={resetting.id}
          user={resetting}
          onCancel={() => setResetting(null)}
          onDone={async () => {
            setMessage(`${resetting.username} has a new temporary password.`)
            setResetting(null)
            await load()
          }}
        />
      ) : (
        <NewUserForm
          onDone={async (name) => {
            setMessage(`${name} was created.`)
            await load()
          }}
        />
      )}
    </section>
  )
}

const TEMPORARY_HINT = 'At least 10 characters. They replace it when they first sign in.'

function NewUserForm({ onDone }: { onDone: (name: string) => Promise<void> }) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')

  async function submit() {
    await createUser(username, password)
    setUsername('')
    setPassword('')
    await onDone(username)
  }

  return (
    <div className="card">
      <h2>Create a user</h2>
      <Form submitLabel="Create user" onSubmit={submit}>
        <Field label="Username" value={username} onChange={setUsername} />
        <Field
          label="Temporary password"
          type="password"
          value={password}
          onChange={setPassword}
          autoComplete="new-password"
          hint={TEMPORARY_HINT}
        />
      </Form>
    </div>
  )
}

type PasswordFormProps = { user: User; onCancel: () => void; onDone: () => Promise<void> }

function PasswordForm({ user, onCancel, onDone }: PasswordFormProps) {
  const [password, setPassword] = useState('')

  return (
    <div className="card">
      <h2>Reset password for {user.username}</h2>
      <Form
        submitLabel="Set temporary password"
        onSubmit={async () => {
          await resetPassword(user.id, password)
          await onDone()
        }}
      >
        <Field
          label="Temporary password"
          type="password"
          value={password}
          onChange={setPassword}
          autoComplete="new-password"
          hint={TEMPORARY_HINT}
        />
      </Form>
      <button type="button" className="secondary" onClick={onCancel}>
        Cancel
      </button>
    </div>
  )
}
