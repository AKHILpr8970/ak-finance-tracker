import { useState } from 'react'
import { changePassword } from './api'
import { Field, Form } from './Form'

type Props = { forced: boolean; onChanged: () => Promise<void> }

export function PasswordPage({ forced, onChanged }: Props) {
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [repeat, setRepeat] = useState('')

  async function submit() {
    if (next !== repeat) throw new Error('The two new passwords are different.')
    await changePassword(current, next)
    await onChanged()
  }

  return (
    <section className="card">
      <h1>{forced ? 'Choose your own password' : 'Change password'}</h1>
      <p>
        {forced
          ? 'The admin gave you a temporary password. Replace it to continue.'
          : 'You will sign in again with the new password.'}
      </p>
      <Form submitLabel="Save password" onSubmit={submit}>
        <Field
          label={forced ? 'Temporary password' : 'Current password'}
          type="password"
          value={current}
          onChange={setCurrent}
          autoComplete="current-password"
        />
        <Field
          label="New password"
          type="password"
          value={next}
          onChange={setNext}
          autoComplete="new-password"
          hint="At least 10 characters"
        />
        <Field
          label="Repeat new password"
          type="password"
          value={repeat}
          onChange={setRepeat}
          autoComplete="new-password"
        />
      </Form>
    </section>
  )
}
