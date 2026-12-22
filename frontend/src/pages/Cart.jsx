import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'
import { useApi } from '../hooks'
import { rupees } from '../money'
import { celebrate, toast } from '../ui'
import AddressPicker from '../AddressPicker'
import { payOnline } from '../razorpay'
import QRCode from 'qrcode'

export default function Cart({ onCart }) {
  const { data, error, reload } = useApi('/cart')
  const [busy, setBusy] = useState(false)
  const [demo, setDemo] = useState(null) // the address, while the demo QR is open
  const navigate = useNavigate()
  const [upi, setUpi] = useState(null) // details of the real UPI QR, while it is open
  // While the demo QR is open, ask every 2 seconds whether a phone has scanned it.
  useEffect(() => {
    if (!demo) return
    const timer = setInterval(() => {
      api(`/payments/demo/${demo.token}`)
        .then(({ paid }) => {
          if (!paid) return
          clearInterval(timer)
          done()
        })
        .catch(() => {})
    }, 2000)
    return () => clearInterval(timer)
  }, [demo])

  const setQuantity = (line, quantity) =>
    api(`/cart/${line.productId}`, { method: 'PUT', body: { quantity } })
      .then(() => {
        reload()
        onCart()
        toast(quantity > 0 ? `${line.name}: quantity ${quantity}` : `Removed ${line.name}`, 'info')
      })
      .catch((e) => toast(e.message, 'error'))

  async function checkout(e) {
    e.preventDefault()
    const method = e.nativeEvent.submitter?.value
    const online = method === 'online'
    const body = Object.fromEntries(new FormData(e.target))
    if (method === 'upi') {
      try {
        const { uri, upiId } = await api('/payments/upi')
        setUpi({ upiId, address: body.address, qr: await QRCode.toDataURL(uri, { width: 220, margin: 1 }) })
      } catch (err) {
        toast(err.message, 'error')
      }
      return
    }
    if (method === 'demo') {
      try {
        const { token, url } = await api('/payments/demo/start', { method: 'POST', body })
        setDemo({ token, address: body.address, qr: await QRCode.toDataURL(url, { width: 220, margin: 1 }) })
      } catch (err) {
        toast(err.message, 'error')
      }
      return
    }
    setBusy(true)
    try {
      if (!online) await api('/orders', { method: 'POST', body })
      else if (!(await payOnline(body.address))) {
        toast('Payment cancelled. Your cart is unchanged.', 'info')
        setBusy(false)
        return
      }
      onCart()
      celebrate()
      toast(online ? 'Payment successful, order placed! 🎉' : 'Order placed! 🎉')
      navigate('/orders')
    } catch (err) {
      toast(err.message, 'error')
      setBusy(false)
    }
  }

  function done() {
    setDemo(null)
    onCart()
    celebrate()
    toast('Demo payment successful. No money was taken.')
    navigate('/orders')
  }

  async function finishDemo() {
    setBusy(true)
    try {
      await api('/payments/demo', { method: 'POST', body: { address: demo.address } })
      done()
    } catch (err) {
      toast(err.message, 'error')
      setBusy(false)
      setDemo(null)
    }
  }

  async function upiPaid() {
    setBusy(true)
    try {
      await api('/payments/upi', { method: 'POST', body: { address: upi.address } })
      onCart()
      toast('Order saved. Payment is not verified until the bank statement is checked.', 'info')
      navigate('/orders')
    } catch (err) {
      toast(err.message, 'error')
      setBusy(false)
      setUpi(null)
    }
  }

  if (!data) return <p>{error || 'Loading…'}</p>
  if (data.lines.length === 0) return (
    <div className="card empty">
      <span>🛒</span>
      <h2>Your cart is empty</h2>
      <button onClick={() => navigate('/')}>Start shopping</button>
    </div>
  )

  return (
    <>
      <h1>Cart</h1>
      {data.lines.map((l) => (
        <div key={l.productId} className="card row">
          <strong className="grow">{l.name}</strong>
          <button className="secondary" aria-label="Decrease" onClick={() => setQuantity(l, l.quantity - 1)}>−</button>
          <span>{l.quantity}</span>
          <button className="secondary" aria-label="Increase" disabled={l.quantity >= 10}
                  onClick={() => setQuantity(l, l.quantity + 1)}>+</button>
          <span className="price">{rupees(l.price * l.quantity)}</span>
          <button className="secondary" aria-label={`Remove ${l.name}`} onClick={() => setQuantity(l, 0)}>🗑️</button>
        </div>
      ))}
      <form className="card" onSubmit={checkout}>
        <h2>Total: {rupees(data.total)}</h2>
        <AddressPicker />
        <div className="row">
          <button value="online" disabled={busy}>📱 Pay online (UPI / card)</button>
          <button value="demo" disabled={busy}>🔳 Demo QR (free)</button>
          <button value="upi" disabled={busy}>₹ UPI to shop (real money)</button>
          <button value="cod" className="secondary" disabled={busy}>Cash on delivery</button>
        </div>
        <p className="muted">Online payment runs in Razorpay test mode. No real money is taken.</p>
      </form>
      {upi && (
        <div className="overlay">
          <div className="card dialog popup" role="dialog" aria-label="UPI payment">
            <span className="tag URGENT">REAL PAYMENT · MONEY WILL BE DEDUCTED</span>
            <h2>{rupees(data.total)}</h2>
            <img className="qr" src="/my-upi-qr.png" alt="UPI QR code"
                 onError={(e) => { e.currentTarget.onerror = null; e.currentTarget.src = upi.qr }} />
            <p className="muted">Scan with a UPI app and pay exactly {rupees(data.total)} to {upi.upiId}</p>
            <div className="row center-row">
              <button disabled={busy} onClick={upiPaid}>I have paid</button>
              <button className="secondary" disabled={busy} onClick={() => setUpi(null)}>Cancel</button>
            </div>
          </div>
        </div>
      )}
      {demo && (
        <div className="overlay">
          <div className="card dialog popup" role="dialog" aria-label="Demo payment">
            <span className="tag">DEMO ONLY · NOT A REAL PAYMENT</span>
            <h2>{rupees(data.total)}</h2>
            <img className="qr" src={demo.qr} alt="Demo QR code" />
            <p className="muted">Scan with your phone camera (same Wi-Fi). Not a UPI app. Waiting for the scan…</p>
            <div className="row center-row">
              <button disabled={busy} onClick={finishDemo}>No phone? Pay now (demo)</button>
              <button className="secondary" disabled={busy} onClick={() => setDemo(null)}>Cancel</button>
            </div>
          </div>
        </div>
      )}
    </>
  )
}
