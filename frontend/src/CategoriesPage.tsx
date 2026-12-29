import { useState } from 'react'
import { createCategory, deleteCategory, getCategories, renameCategory, type Category } from './api'
import { Field, Form } from './Form'
import { errorText, Messages, RowActions, useLoaded } from './shared'

export function CategoriesPage() {
  const categories = useLoaded(getCategories, [] as Category[])
  const [editing, setEditing] = useState<Category | null>(null)
  const [message, setMessage] = useState('')
  const [actionError, setActionError] = useState('')

  async function saved(text: string) {
    setEditing(null)
    setActionError('')
    setMessage(text)
    await categories.reload()
  }

  async function remove(category: Category) {
    if (!window.confirm(`Delete the category "${category.name}"?`)) return
    try {
      await deleteCategory(category.id)
      await saved(`${category.name} was deleted.`)
    } catch (e) {
      setMessage('')
      setActionError(errorText(e))
    }
  }

  return (
    <section>
      <h1>Expense categories</h1>
      <Messages message={message} error={actionError || categories.error} />
      <CategoryForm
        key={editing?.id ?? 'new'}
        category={editing}
        onSaved={saved}
        onCancel={() => setEditing(null)}
      />
      <table>
        <thead>
          <tr>
            <th>Name</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          {categories.data.map((category) => (
            <tr key={category.id}>
              <td>{category.name}</td>
              <td>
                <RowActions
                  name={category.name}
                  onEdit={() => setEditing(category)}
                  onDelete={() => remove(category)}
                />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  )
}

type CategoryFormProps = {
  category: Category | null
  onSaved: (message: string) => Promise<void>
  onCancel: () => void
}

function CategoryForm({ category, onSaved, onCancel }: CategoryFormProps) {
  const [name, setName] = useState(category?.name ?? '')

  async function submit() {
    if (category) {
      await renameCategory(category.id, name)
      await onSaved('The category was renamed.')
    } else {
      await createCategory(name)
      setName('')
      await onSaved(`${name} was added.`)
    }
  }

  return (
    <div className="card">
      <h2>{category ? `Rename ${category.name}` : 'Add a category'}</h2>
      <Form submitLabel={category ? 'Save name' : 'Add category'} onSubmit={submit}>
        <Field label="Name" value={name} onChange={setName} />
      </Form>
      {category && (
        <button type="button" className="secondary" onClick={onCancel}>
          Cancel
        </button>
      )}
    </div>
  )
}
