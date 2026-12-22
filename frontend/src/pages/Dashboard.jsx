import { useApi } from '../hooks'
import { rupees } from '../money'
import OrderCard from '../OrderCard'
import StockEditor from '../StockEditor'
import { moveOrder } from '../moveOrder'

export default function Dashboard() {
  const summary = useApi('/admin/summary')
  const orders = useApi('/admin/orders')
  const reload = () => { summary.reload(); orders.reload() }
  const s = summary.data

  return (
    <>
      <h1>Dashboard</h1>
      {s && (
        <div className="grid">
          <div className="card">Customers<div className="price">{s.customers}</div></div>
          <div className="card">Orders<div className="price">{s.orders}</div></div>
          <div className="card">Order value<div className="price">{rupees(s.orderValue)}</div></div>
        </div>
      )}
      <h2>Low stock (5 or fewer)</h2>
      {s?.lowStock.length === 0 && <p className="muted">Nothing is running low.</p>}
      {s?.lowStock.map((p) => (
        <div key={p.id} className="card row">
          <span className="grow">{p.name}</span>
          <StockEditor key={p.stock} product={p} onSaved={reload} />
        </div>
      ))}
      <h2>Recent orders</h2>
      {orders.data?.length === 0 && <p className="muted">No orders yet.</p>}
      {orders.data?.map(({ customer, order }) => (
        <OrderCard key={order.id} order={order} customer={customer} onMove={moveOrder(reload)} />
      ))}
    </>
  )
}
