import { useEffect, useState } from 'react'

// Any file can call toast() or celebrate(); <Toasts /> listens and draws them.
const bus = new EventTarget()
const emit = (name, detail) => bus.dispatchEvent(new CustomEvent(name, { detail }))
export const toast = (message, type = 'success') => emit('toast', { message, type })
export const celebrate = () => emit('party')

const icons = { success: '✅', error: '⚠️', info: '💡' }

export function Toasts() {
  const [items, setItems] = useState([])
  const [party, setParty] = useState(0)

  useEffect(() => {
    const remove = (id) => setItems((all) => all.filter((t) => t.id !== id))
    const add = ({ detail }) => {
      const id = Math.random()
      setItems((all) => [...all.filter((t) => t.message !== detail.message).slice(-3), { ...detail, id }])
      setTimeout(() => remove(id), 3500)
    }
    let timer
    const start = () => {
      setParty(Date.now())
      clearTimeout(timer)
      timer = setTimeout(() => setParty(0), 3000)
    }
    bus.addEventListener('toast', add)
    bus.addEventListener('party', start)
    return () => {
      bus.removeEventListener('toast', add)
      bus.removeEventListener('party', start)
    }
  }, [])

  return (
    <>
      <div className="toasts" role="status">
        {items.map((t) => (
          <button key={t.id} className={`toast ${t.type}`}
                  onClick={() => setItems((all) => all.filter((x) => x.id !== t.id))}>
            {icons[t.type]} {t.message}
          </button>
        ))}
      </div>
      {party > 0 && (
        <div className="confetti" key={party} aria-hidden="true">
          {Array.from({ length: 40 }, (_, i) => (
            <span key={i} style={{ left: `${(i * 37) % 100}%`, animationDelay: `${(i % 10) / 10}s` }}>
              {['🎉', '✨', '🎊', '⭐'][i % 4]}
            </span>
          ))}
        </div>
      )}
    </>
  )
}
