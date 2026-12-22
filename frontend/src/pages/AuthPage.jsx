import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api'
import { toast } from '../ui'

export default function AuthPage({ mode, config, onAuth }) {
  const register = mode === 'register'
  const [busy, setBusy] = useState(false)
  const navigate = useNavigate()

  async function submit(e) {
    e.preventDefault()
    setBusy(true)
    try {
      const body = Object.fromEntries(new FormData(e.target))
      const user = await api(register ? '/auth/register' : '/auth/login', { method: 'POST', body })
      onAuth(user)
      toast(`Welcome, ${user.name}!`)
      navigate('/')
    } catch (err) {
      toast(err.message, 'error')
      setBusy(false)
    }
  }

  return (
    <div className="card auth">
      <h1>🛍️ ShopSmart</h1>
      <p className="muted">{register ? 'Create your account' : 'Sign in to continue'}</p>
      <form onSubmit={submit}>
        {register && <input name="name" placeholder="Full name" required maxLength={100} />}
        <input name="email" type="email" placeholder="Email" required />
        <input name="password" type="password" placeholder="Password" required
               minLength={register ? 8 : undefined} maxLength={72}
               autoComplete={register ? 'new-password' : 'current-password'} />
        {!register && <Link to="/forgot-password">Forgot password?</Link>}
        <button disabled={busy}>{register ? 'Register' : 'Log in'}</button>
      </form>
      {config.googleEnabled && <a className="google" href="/oauth2/authorization/google">Continue with Google</a>}
      <p>
        {register
          ? <>Already registered? <Link to="/login">Log in</Link></>
          : <>New user? <Link to="/register">Create an account</Link></>}
      </p>
    </div>
  )
}
