import { useEffect, useState } from 'react'
import { api } from './api.js'

export default function PersonalAssistantChat({ businessId }) {
  const [messages, setMessages] = useState([])
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [commerceRequest, setCommerceRequest] = useState('')
  const [offers, setOffers] = useState([])
  const [commerceAnswer, setCommerceAnswer] = useState('')
  const [commerceBusy, setCommerceBusy] = useState(false)
  const [agentThread, setAgentThread] = useState(null)
  const [agentBusy, setAgentBusy] = useState(false)
  useEffect(() => {
    setMessages([])
    if (businessId) api(`/api/personal-assistant/chat/business/${businessId}`).then(setMessages).catch((cause) => setError(cause.message))
  }, [businessId])
  async function send(event) {
    event.preventDefault()
    if (!businessId || !message.trim()) return
    setBusy(true); setError('')
    const text = message.trim()
    try {
      const reply = await api(`/api/personal-assistant/chat/business/${businessId}`, { method: 'POST', body: { message: text } })
      const userMessage = { id: `local-${Date.now()}`, role: 'USER', body: text, createdAt: new Date().toISOString() }
      setMessages((current) => [...current, userMessage, reply]); setMessage('')
    } catch (cause) { setError(cause.message) } finally { setBusy(false) }
  }
  async function clearHistory() {
    try { await api(`/api/personal-assistant/chat/business/${businessId}`, { method: 'DELETE' }); setMessages([]); setError('') }
    catch (cause) { setError(cause.message) }
  }
  async function compareOffers(event) {
    event.preventDefault()
    if (!commerceRequest.trim()) return
    setCommerceBusy(true); setError('')
    try { const result = await api('/api/customer/assistant/compare', { method: 'POST', body: { request: commerceRequest.trim() } }); setOffers(result.offers || []); setCommerceAnswer(result.answer || '') }
    catch (cause) { setError(cause.message) }
    finally { setCommerceBusy(false) }
  }
  async function startAgentCommerce(offer) {
    setAgentBusy(true); setError('')
    try {
      const result = await api('/api/personal-assistant/agent-commerce/threads', {
        method: 'POST',
        body: {
          billingBusinessId: businessId,
          sellerBusinessId: offer.businessId,
          request: commerceRequest.trim(),
          variantId: offer.variantId,
        },
      })
      setAgentThread(result)
    } catch (cause) { setError(cause.message) } finally { setAgentBusy(false) }
  }
  async function approveAgentCommerce() {
    if (!agentThread) return
    setAgentBusy(true); setError('')
    try {
      const result = await api(`/api/personal-assistant/agent-commerce/threads/${agentThread.threadId}/approve`, {
        method: 'POST',
        body: { approvalToken: agentThread.approvalToken },
      })
      setAgentThread(result)
    } catch (cause) { setError(cause.message) } finally { setAgentBusy(false) }
  }
  async function cancelAgentCommerce() {
    if (!agentThread) return
    setAgentBusy(true); setError('')
    try {
      await api(`/api/personal-assistant/agent-commerce/threads/${agentThread.threadId}`, { method: 'DELETE' })
      setAgentThread((current) => ({ ...current, status: 'CANCELLED' }))
    } catch (cause) { setError(cause.message) } finally { setAgentBusy(false) }
  }
  return <section className="personal-assistant-chat">
    <div className="personal-assistant-chat-heading"><div><strong>Talk with your personal assistant</strong><p>It uses your saved style and recent chat. It drafts and answers; it cannot send messages or commit purchases.</p></div><button type="button" className="text-button" onClick={clearHistory} disabled={!businessId || !messages.length}>Clear history</button></div>
    <div className="personal-assistant-chat-history" aria-live="polite">{messages.map((item) => <article key={item.id} className={item.role === 'USER' ? 'personal-chat-user' : 'personal-chat-assistant'}><strong>{item.role === 'USER' ? 'You' : 'Assistant'}</strong><p>{item.body}</p><small>{new Date(item.createdAt).toLocaleString()}</small></article>)}{!messages.length && <p>Ask for help writing or planning a message. Your conversation is saved under this account and business until you clear it.</p>}</div>
    <form onSubmit={send}><label>Message<textarea maxLength={2000} value={message} onChange={(event) => setMessage(event.target.value)} required /></label><button className="small-action" disabled={busy || !businessId}>{busy ? 'Thinking…' : 'Send to assistant'}</button>{error && <p className="store-error">{error}</p>}</form>
    <div className="personal-assistant-commerce"><strong>Find products and ask a business</strong><p>Compare live public offers, let your assistant discuss an offer with the seller assistant, and approve any resulting order yourself.</p><form className="inline-form" onSubmit={compareOffers}><input maxLength={400} value={commerceRequest} onChange={(event) => setCommerceRequest(event.target.value)} placeholder="What product or service are you looking for?" required/><button disabled={commerceBusy}>{commerceBusy ? 'Searching…' : 'Find offers'}</button></form>{commerceAnswer && <p>{commerceAnswer}</p>}{offers.map((offer) => <article key={offer.variantId}><div><strong>{offer.name} · {offer.variant}</strong><p>{offer.reason}</p><small>{offer.businessName} · {offer.currency} {Number(offer.price).toFixed(2)} · {offer.available} available</small></div><span className="store-offer-actions"><button type="button" className="small-action" disabled={agentBusy || !commerceRequest.trim()} onClick={() => startAgentCommerce(offer)}>Ask both assistants</button><a className="text-button" href={`/store/${offer.businessId}?chat=1&ask=${encodeURIComponent(`Hi, I have a question about ${offer.name} (${offer.variant}). Is it available, and can you share more details?`)}`}>Ask seller</a></span></article>)}</div>
    {agentThread && <div className="personal-agent-commerce"><strong>Agent-to-agent proposal</strong><p>Status: {agentThread.status} · expires {new Date(agentThread.expiresAt).toLocaleTimeString()}</p>{agentThread.messages.map((item) => <article key={item.id}><small>{item.role.replace('_', ' ')}</small><p>{item.body}</p></article>)}{agentThread.proposals.length > 0 && <div>{agentThread.proposals.map((item) => <p key={item.variantId}><strong>{item.product}</strong> · {item.quantity} × {Number(item.unitPrice).toFixed(2)} = {Number(item.lineTotal).toFixed(2)} · {item.status}</p>)}</div>}{agentThread.status === 'PROPOSED' && <div className="store-offer-actions"><button type="button" className="primary-button" disabled={agentBusy} onClick={approveAgentCommerce}>{agentBusy ? 'Submitting…' : 'Approve and submit order'}</button><button type="button" className="text-button" disabled={agentBusy} onClick={cancelAgentCommerce}>Decline proposal</button></div>}{agentThread.status === 'APPROVED' && <p>{agentThread.message} Order ID: {agentThread.orderId}</p>}</div>}
  </section>
}
