import { useState } from 'react'
import { api } from '../api'
import { rupees } from '../money'
import { toast } from '../ui'

const ideas = ['I need an i7 laptop under 70k', 'Suggest a phone under 30000', 'What did I order?']

export default function Assistant({ onCart, canBuy }) {
  const [turns, setTurns] = useState([])
  const [question, setQuestion] = useState('')
  const [busy, setBusy] = useState(false)

  async function ask(text) {
    if (busy || !text.trim()) return
    setBusy(true)
    setQuestion('')
    const history = turns.slice(-8).map((t) => ({ role: t.role, text: t.text }))
    setTurns([...turns, { role: 'user', text }])
    try {
      const { answer, products } = await api('/ai/chat', { method: 'POST', body: { question: text, history } })
      setTurns((all) => [...all, { role: 'assistant', text: answer, products }])
    } catch (err) {
      setTurns(turns)
      setQuestion(text)
      toast(err.message, 'error')
    } finally {
      setBusy(false)
    }
  }

  async function add(product) {
    try {
      const cart = await api('/cart')
      const current = cart.lines.find((l) => l.productId === product.id)?.quantity ?? 0
      await api(`/cart/${product.id}`, { method: 'PUT', body: { quantity: Math.min(current + 1, 10) } })
      onCart()
      toast(`${product.name} added to cart`)
    } catch (err) {
      toast(err.message, 'error')
    }
  }

  return (
    <>
      <h1>🤖 Shopping assistant</h1>
      <p className="muted">Tell me what you need and your budget. You can ask follow-up questions.</p>
      <div className="chips">
        {ideas.map((idea) => (
          <button key={idea} type="button" className="secondary" disabled={busy} onClick={() => ask(idea)}>{idea}</button>
        ))}
      </div>
      {turns.map((t, i) => (
        <div key={i} className={`card ${t.role}`}>
          <div className="pre">{t.text}</div>
          {t.products?.map((p) => (
            <div key={p.id} className="row suggestion">
              <span className="grow"><strong>{p.name}</strong> <span className="price">{rupees(p.price)}</span></span>
              {canBuy && <button disabled={!p.stock} onClick={() => add(p)}>Add to cart</button>}
            </div>
          ))}
        </div>
      ))}
      {busy && <div className="card muted">Thinking…</div>}
      <form className="row" onSubmit={(e) => { e.preventDefault(); ask(question) }}>
        <input className="grow" value={question} placeholder="e.g. i7 laptop under 70k" maxLength={500}
               onChange={(e) => setQuestion(e.target.value)} required />
        <button disabled={busy}>Ask</button>
      </form>
    </>
  )
}
