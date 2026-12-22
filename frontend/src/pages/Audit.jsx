import { useApi } from '../hooks'

export default function Audit() {
  const { data } = useApi('/audit')
  return (
    <>
      <h1>Audit log</h1>
      {data?.map((e) => (
        <div key={e.id} className="card row">
          <strong className="grow">{e.action}</strong>
          <span>{e.target}</span>
          <span className="muted">{e.actorId ? `user ${e.actorId}` : 'system'}</span>
          <span className="muted">{new Date(e.createdAt).toLocaleString()}</span>
        </div>
      ))}
    </>
  )
}
