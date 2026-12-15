import { useEffect, useState } from 'react'
import { api, session } from './api.js'

export default function InviteAccept() {
  const token = new URLSearchParams(window.location.search).get('token') || ''
  const [message, setMessage] = useState('Checking invitation…')
  useEffect(() => { if (!session.token()) { setMessage('Sign in or create your DY Commerce account, then reopen this invitation link. Invitations must be accepted by the invited email address.'); return } if (!token) { setMessage('This invitation link is missing its token.'); return } api(`/api/business-invitations/${encodeURIComponent(token)}/accept`, { method: 'POST', body: {} }).then((business) => { setMessage(`You joined ${business.name}. Returning to your businesses…`); window.setTimeout(() => { window.location.href = '/' }, 1200) }).catch((error) => setMessage(error.message)) }, [token])
  return <main className="site-editor"><h1>Business invitation</h1><p>{message}</p><a href="/">Go to sign in</a></main>
}
