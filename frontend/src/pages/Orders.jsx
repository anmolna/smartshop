import { useApi } from '../hooks'
import OrderCard from '../OrderCard'

export default function Orders() {
  const { data } = useApi('/orders')
  return (
    <>
      <h1>Your orders</h1>
      {data?.length === 0 && <p className="muted">No orders yet.</p>}
      {data?.map((o) => <OrderCard key={o.id} order={o} />)}
    </>
  )
}
