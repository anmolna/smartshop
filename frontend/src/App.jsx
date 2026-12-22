import { useEffect, useState } from 'react'
import { Navigate, NavLink, Route, Routes } from 'react-router-dom'
import { api } from './api'
import { toast } from './ui'
import AuthPage from './pages/AuthPage'
import ForgotPassword from './pages/ForgotPassword'
import Shop from './pages/Shop'
import Cart from './pages/Cart'
import Orders from './pages/Orders'
import Assistant from './pages/Assistant'
import Manage from './pages/Manage'
import Users from './pages/Users'
import Customers from './pages/Customers'
import Dashboard from './pages/Dashboard'
import Audit from './pages/Audit'

export default function App() {
  const [user, setUser] = useState(undefined) // undefined = still checking
  const [config, setConfig] = useState({ googleEnabled: false })

  const [count, setCount] = useState(0)
  const refreshCart = () =>
    api('/cart').then((c) => setCount(c.lines.reduce((n, l) => n + l.quantity, 0))).catch(() => {})
  useEffect(() => { if (user && user.role !== 'ADMIN') refreshCart() }, [user])

  useEffect(() => {
    // The first call also sets the CSRF cookie.
    api('/auth/config')
      .then(setConfig)
      .then(() => api('/auth/me'))
      .then(setUser)
      .catch(() => setUser(null))
  }, [])

  if (user === undefined) return <p className="center">Loading…</p>

  if (!user) {
    return (
      <Routes>
        <Route path="/login" element={<AuthPage key="login" mode="login" config={config} onAuth={setUser} />} />
        <Route path="/register" element={<AuthPage key="register" mode="register" config={config} onAuth={setUser} />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    )
  }

  const admin = user.role === 'ADMIN'
  const logout = () =>
    api('/auth/logout', { method: 'POST' })
      .then(() => { setUser(null); toast('Logged out. See you soon!', 'info') })
      .catch((e) => toast(e.message, 'error'))

  // Hiding links is for convenience only. The server enforces every permission.
  return (
    <>
      <nav>
        <strong className="logo">🛍️ ShopSmart</strong>
        <NavLink to="/" end>🏠 Shop</NavLink>
        {!admin && <NavLink to="/cart">🛒 Cart <span key={count} className="badge">{count}</span></NavLink>}
        {!admin && <NavLink to="/orders">📦 Orders</NavLink>}
        <NavLink to="/assistant">🤖 AI assistant</NavLink>
        {admin && <NavLink to="/manage">Add product</NavLink>}
        {admin && <NavLink to="/dashboard">Dashboard</NavLink>}
        {admin && <NavLink to="/customers">Customers</NavLink>}
        {admin && <NavLink to="/users">Users</NavLink>}
        {admin && <NavLink to="/audit">Audit log</NavLink>}
        <span className="spacer" />
        <span className="muted">👋 {user.name}</span>
        <button className="secondary" onClick={logout}>Log out</button>
      </nav>
      <main>
        <Routes>
          <Route path="/" element={<Shop onCart={refreshCart} canBuy={!admin} />} />
          {!admin && <Route path="/cart" element={<Cart onCart={refreshCart} />} />}
          {!admin && <Route path="/orders" element={<Orders />} />}
          {admin && <Route path="/dashboard" element={<Dashboard />} />}
          {admin && <Route path="/customers" element={<Customers />} />}
          <Route path="/assistant" element={<Assistant onCart={refreshCart} canBuy={!admin} />} />
          {admin && <Route path="/manage" element={<Manage />} />}
          {admin && <Route path="/users" element={<Users me={user} />} />}
          {admin && <Route path="/audit" element={<Audit />} />}
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
    </>
  )
}
