import { useEffect, useState } from 'react'
import { api } from './api.js'

export default function WebsiteChat({ businessId, slug, storefront = false, initialMessage = '' }) {
  const key = `dy-commerce-website-chat-${businessId}`
  const [token, setToken] = useState(() => window.sessionStorage.getItem(key) || '')
  const [messages, setMessages] = useState([])
  const [name, setName] = useState('')
  const [body, setBody] = useState('')
  const [open, setOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  useEffect(() => {
    if (new URLSearchParams(window.location.search).get('chat') === '1' || initialMessage) setOpen(true)
    if (initialMessage) setBody(initialMessage)
  }, [initialMessage])

  useEffect(() => {
    if (!token) { setMessages([]); return undefined }
    let active = true
    const refresh = () => api(`/api/sites/chat/${token}`).then((result) => { if (active) { setMessages(result.messages || []); setError('') } }).catch((cause) => {
      if (active && cause.status === 404) { window.sessionStorage.removeItem(key); setToken(''); setMessages([]); setError('This chat session expired. Send another message to start a new chat.') }
    })
    refresh()
    const timer = window.setInterval(refresh, 4000)
    return () => { active = false; window.clearInterval(timer) }
  }, [token, key])

  async function send(event) {
    event.preventDefault()
    if (!body.trim()) return
    setBusy(true); setError('')
    try {
      if (token) {
        const message = await api(`/api/sites/chat/${token}/messages`, { method: 'POST', body: { body: body.trim() } })
        setMessages((current) => [...current, message])
      } else {
        const started = await api(storefront ? `/api/storefront/${businessId}/chat` : `/api/sites/${businessId}/${slug}/chat`, { method: 'POST', body: { name: name.trim(), message: body.trim() } })
        window.sessionStorage.setItem(key, started.token)
        setToken(started.token)
      }
      setBody('')
    } catch (cause) { setError(cause.message) } finally { setBusy(false) }
  }

  return <aside className="website-chat-widget">
    <button type="button" className="published-cta" aria-expanded={open} onClick={() => setOpen((value) => !value)}>{open ? 'Close chat' : 'Chat with us'}</button>
    {open && <section className="website-chat-panel" aria-label="Chat with the business">
      <h3>Chat with {name || 'the business'}</h3>
      <p>Send a message to the business. Replies will appear here while this browser session is active.</p>
      <div className="website-chat-messages" aria-live="polite">{messages.map((message) => <article key={message.id} className={message.senderType === 'CUSTOMER' ? 'website-chat-customer' : 'website-chat-staff'}><strong>{message.senderType === 'CUSTOMER' ? 'You' : 'Business'}</strong><p>{message.body}</p><small>{new Date(message.createdAt).toLocaleString()}</small></article>)}{!messages.length && <p>No messages yet. Start the conversation below.</p>}</div>
      <form onSubmit={send}>
        {!token && <label>Your name<input required maxLength={120} value={name} onChange={(event) => setName(event.target.value)} /></label>}
        <label>Message<textarea required maxLength={4000} value={body} onChange={(event) => setBody(event.target.value)} /></label>
        <button className="published-cta" disabled={busy}>{busy ? 'Sending…' : 'Send message'}</button>
        {error && <p role="alert">{error}</p>}
      </form>
    </section>}
  </aside>
}
