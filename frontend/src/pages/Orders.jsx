import { useApi } from '../hooks'
import { rupees } from '../money'

export default function Orders() {
  const { data } = useApi('/orders')
  return (
    <>
      <h1>Your orders</h1>
      {data?.length === 0 && <p className="muted">No orders yet.</p>}
      {data?.map((o) => (
        <div key={o.id} className="card">
          <strong>Order #{o.id}</strong> <span className="tag">{o.status}</span>{' '}
          <span className="muted">{new Date(o.createdAt).toLocaleString()}</span>
          {o.items.map((i, n) => <p key={n}>{i.quantity} × {i.name}</p>)}
          <strong>{rupees(o.total)}</strong>
          <p className="muted pre">
            {o.address}{' '}
            <a target="_blank" rel="noreferrer"
               href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(o.address.split('\n').pop())}`}>
              Open in Google Maps
            </a>
          </p>
        </div>
      ))}
    </>
  )
}
