const csrfToken = () => document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1]

export async function api(path, { method = 'GET', body } = {}) {
  const headers = {}
  if (body) headers['Content-Type'] = 'application/json'
  if (method !== 'GET') headers['X-XSRF-TOKEN'] = decodeURIComponent(csrfToken() ?? '')

  const res = await fetch('/api' + path, { method, headers, body: body && JSON.stringify(body) })
  if (!res.ok) {
    const problem = await res.json().catch(() => ({}))
    const error = new Error(problem.detail || problem.message || `Request failed (${res.status})`)
    error.status = res.status
    throw error
  }
  return res.status === 204 ? null : res.json()
}
