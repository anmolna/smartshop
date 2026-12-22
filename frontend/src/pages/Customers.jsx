import { useState } from 'react'
import { useApi } from '../hooks'
import { rupees } from '../money'
import OrderCard from '../OrderCard'
import { moveOrder } from '../moveOrder'

function History({ customer, onBack }) {
  const { data, reload } = useApi(`/admin/customers/${customer.id}/orders`)
  return (
    <>
      <button className="secondary" onClick={onBack}>← All customers</button>
      <h1>{customer.name}</h1>
      <p className="muted">{customer.email} · latest 50 orders</p>
      {data?.length === 0 && <p className="muted">No orders yet.</p>}
      {data?.map((o) => <OrderCard key={o.id} order={o} onMove={moveOrder(reload)} />)}
    </>
  )
}

export default function Customers() {
  const { data } = useApi('/admin/customers')
  const [selected, setSelected] = useState(null)
  if (selected) return <History customer={selected} onBack={() => setSelected(null)} />

  return (
    <>
      <h1>Customers</h1>
      {data?.length === 0 && <p className="muted">No customers yet.</p>}
      {data?.map((c) => (
        <div key={c.id} className="card row">
          <span className="grow"><strong>{c.name}</strong> <span className="muted">{c.email}</span></span>
          <span>{c.orders} orders · {rupees(c.total)}</span>
          <button onClick={() => setSelected(c)}>View history</button>
        </div>
      ))}
    </>
  )
}
