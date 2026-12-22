import { api } from './api'
import { toast } from './ui'

export const moveOrder = (reload) => (id, delivery) =>
  api(`/admin/orders/${id}`, { method: 'PATCH', body: { delivery } })
    .then(() => toast(`Order #${id}: ${delivery.toLowerCase()}`))
    .catch((e) => toast(e.message, 'error'))
    .finally(reload)
