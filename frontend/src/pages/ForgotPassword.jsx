import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api'
import { toast } from '../ui'

export default function ForgotPassword() {
  const [email, setEmail] = useState('')
  const [sent, setSent] = useState(false)
  const [busy, setBusy] = useState(false)
  const navigate = useNavigate()

  async function sendOtp(e) {
    e?.preventDefault()
    setBusy(true)
    try {
      await api('/auth/forgot-password', { method: 'POST', body: { email } })
      setSent(true)
      toast('If that email has an account, an OTP is on its way', 'info')
    } catch (err) {
      toast(err.message, 'error')
    }
    setBusy(false)
  }

  async function changePassword(e) {
    e.preventDefault()
    const { code, password, confirm } = Object.fromEntries(new FormData(e.target))
    if (password !== confirm) return toast('The passwords do not match', 'error')
    setBusy(true)
    try {
      await api('/auth/reset-password', { method: 'POST', body: { email, code, password } })
      toast('Password changed. Log in with the new one.')
      navigate('/login')
    } catch (err) {
      toast(err.message, 'error')
      setBusy(false)
    }
  }

  return (
    <div className="card auth">
      <h1>Forgot password</h1>
      {!sent
        ? <form key="email" onSubmit={sendOtp}>
            <input type="email" placeholder="Your account email" required
                   value={email} onChange={(e) => setEmail(e.target.value)} />
            <button disabled={busy}>Send OTP</button>
          </form>
        : <form key="otp" onSubmit={changePassword}>
            <p className="muted">Enter the 6-digit OTP sent to {email}. Check spam too.</p>
            <input name="code" placeholder="6-digit OTP" required inputMode="numeric"
                   pattern="[0-9]{6}" maxLength={6} autoComplete="one-time-code" />
            <input name="password" type="password" placeholder="New password" required
                   minLength={8} maxLength={72} autoComplete="new-password" />
            <input name="confirm" type="password" placeholder="Repeat new password" required
                   minLength={8} maxLength={72} autoComplete="new-password" />
            <button disabled={busy}>Change password</button>
            <button type="button" className="secondary" disabled={busy} onClick={() => sendOtp()}>
              Resend OTP (after 1 minute)
            </button>
          </form>}
      <p><Link to="/login">Back to log in</Link></p>
    </div>
  )
}
