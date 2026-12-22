import { useState } from 'react'
import { api } from './api'
import { toast } from './ui'

export default function StockEditor({ product, onSaved }) {
  const [stock, setStock] = useState(String(product.stock))
  const [busy, setBusy] = useState(false)

  async function save() {
    setBusy(true)
    try {
      await api(`/products/${product.id}/stock`, { method: 'PATCH', body: { stock: Number(stock) } })
      toast(`Stock of ${product.name} is now ${Number(stock)}`)
      onSaved()
    } catch (e) {
      toast(e.message, 'error')
    }
    setBusy(false)
  }

  return (
    <div className="row stock">
      <label className="muted">Stock{' '}
        <input type="number" min="0" max="100000" step="1" value={stock}
               aria-label={`Stock of ${product.name}`} onChange={(e) => setStock(e.target.value)} />
      </label>
      <button disabled={busy || !/^\d+$/.test(stock) || Number(stock) === product.stock} onClick={save}>Save</button>
    </div>
  )
}
