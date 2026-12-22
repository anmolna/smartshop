import { api } from '../api'
import { toast } from '../ui'

export default function Manage() {
  async function add(e) {
    e.preventDefault()
    const form = e.target
    try {
      const p = await api('/products', { method: 'POST', body: Object.fromEntries(new FormData(form)) })
      form.reset()
      toast(`Added ${p.name}`)
    } catch (err) {
      toast(err.message, 'error')
    }
  }

  return (
    <form className="card" onSubmit={add}>
      <h1>Add a product</h1>
      <input name="name" placeholder="Name" required maxLength={200} />
      <textarea name="description" placeholder="Description" required maxLength={1000} />
      <input name="category" placeholder="Category" required maxLength={50} />
      <input name="brand" placeholder="Brand" required maxLength={50} />
      <input name="price" type="number" min="1" step="0.01" placeholder="Price" required />
      <input name="stock" type="number" min="0" placeholder="Stock" required />
      <button>Add product</button>
    </form>
  )
}
