const TOKEN_KEY = 'dy.accessToken'
const BUSINESS_KEY = 'dy.activeBusinessId'

export const session = {
  token: () => window.sessionStorage.getItem(TOKEN_KEY),
  setToken: (token) => window.sessionStorage.setItem(TOKEN_KEY, token),
  clear: () => {
    window.sessionStorage.removeItem(TOKEN_KEY)
    window.sessionStorage.removeItem(BUSINESS_KEY)
  },
  activeBusinessId: () => window.sessionStorage.getItem(BUSINESS_KEY),
  setActiveBusinessId: (id) => window.sessionStorage.setItem(BUSINESS_KEY, id),
}

export async function api(path, { method = 'GET', body } = {}) {
  const headers = { Accept: 'application/json' }
  const token = session.token()
  const businessId = session.activeBusinessId()
  if (token) headers.Authorization = `Bearer ${token}`
  if (businessId) headers['X-Business-Id'] = businessId
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  const response = await fetch(path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  const payload = response.status === 204 ? null : await response.json().catch(() => null)
  if (!response.ok) {
    const message = payload?.detail || payload?.message || payload?.error || 'Something went wrong. Please try again.'
    const error = new Error(message)
    error.status = response.status
    throw error
  }
  return payload
}

export async function uploadFile(path, file) {
  const headers = { Accept: 'application/json' }
  const token = session.token()
  const businessId = session.activeBusinessId()
  if (token) headers.Authorization = `Bearer ${token}`
  if (businessId) headers['X-Business-Id'] = businessId
  const form = new FormData()
  form.append('file', file)
  const response = await fetch(path, { method: 'POST', headers, body: form })
  const payload = await response.json().catch(() => null)
  if (!response.ok) {
    const error = new Error(payload?.detail || payload?.message || payload?.error || 'The image could not be uploaded.')
    error.status = response.status
    throw error
  }
  return payload
}
