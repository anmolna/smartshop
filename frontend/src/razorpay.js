import { api } from './api'
import { toast } from './ui'

const loadScript = () => new Promise((resolve, reject) => {
  if (window.Razorpay) return resolve()
  const script = document.createElement('script')
  script.src = 'https://checkout.razorpay.com/v1/checkout.js'
  script.onload = resolve
  script.onerror = () => { script.remove(); reject(new Error('Could not load Razorpay. Check your internet.')) }
  document.body.appendChild(script)
})

/** Resolves true once the server has verified the payment, false if the window was closed. */
export async function payOnline(address) {
  const { keyId, orderId, amount } = await api('/payments/start', { method: 'POST', body: { address } })
  await loadScript()
  return new Promise((resolve, reject) => {
    const checkout = new window.Razorpay({
      key: keyId,
      order_id: orderId,
      amount,
      currency: 'INR',
      name: 'ShopSmart',
      description: 'Test payment',
      theme: { color: '#0284c7' },
      handler: (result) => api('/payments/confirm', { method: 'POST', body: result }).then(() => resolve(true), reject),
      modal: { ondismiss: () => resolve(false) },
    })
    checkout.on('payment.failed', ({ error }) => toast(error.description || 'Payment failed', 'error'))
    checkout.open()
  })
}
