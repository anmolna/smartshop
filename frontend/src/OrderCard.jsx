import { rupees } from './money'

const nextSteps = { PROCESSING: ['SHIPPED', 'CANCELLED'], SHIPPED: ['DELIVERED'] }
const buttonText = { SHIPPED: 'Mark shipped', DELIVERED: 'Mark delivered', CANCELLED: 'Cancel order' }

// onMove is passed only on admin pages.
export default function OrderCard({ order: o, customer, onMove }) {
  return (
    <div className="card">
      <strong>Order #{o.id}</strong> <span className="tag">{o.status}</span>{' '}
      <span className="tag">{o.delivery}</span>{' '}
      <span className="muted">{new Date(o.createdAt).toLocaleString()}</span>
      {customer && <p><strong>{customer}</strong></p>}
      {o.items.map((i, n) => <p key={n}>{i.quantity} × {i.name}</p>)}
      <strong>{rupees(o.total)}</strong>
      <p className="muted pre">
        {o.address}{' '}
        <a target="_blank" rel="noreferrer"
           href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(o.address.split('\n').pop())}`}>
          Open in Google Maps
        </a>
      </p>
      {onMove && (
        <div className="row">
          {nextSteps[o.delivery]?.map((step) => (
            <button key={step} className={step === 'CANCELLED' ? 'secondary' : ''}
                    onClick={() => (step !== 'CANCELLED' || window.confirm(`Cancel order #${o.id}?`)) && onMove(o.id, step)}>
              {buttonText[step]}
            </button>
          ))}
        </div>
      )}
    </div>
  )
}
