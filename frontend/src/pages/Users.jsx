import { api } from '../api'
import { useApi } from '../hooks'
import { toast } from '../ui'

export default function Users({ me }) {
  const { data, reload } = useApi('/users')

  const setRole = (id, role) =>
    api(`/users/${id}/role`, { method: 'PATCH', body: { role } }).then(() => { reload(); toast('Role updated') }).catch((e) => toast(e.message, 'error'))

  return (
    <>
      <h1>Users</h1>
      {data?.map((u) => (
        <div key={u.id} className="card row">
          <span className="grow"><strong>{u.name}</strong> <span className="muted">{u.email}</span></span>
          <select aria-label={`Role of ${u.name}`} value={u.role} disabled={u.id === me.id}
                  onChange={(e) => setRole(u.id, e.target.value)}>
            <option>CUSTOMER</option>
            <option>AGENT</option>
            <option>ADMIN</option>
          </select>
        </div>
      ))}
    </>
  )
}
