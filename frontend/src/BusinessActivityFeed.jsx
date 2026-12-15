import { useEffect, useState } from 'react'
import { api } from './api.js'

export default function BusinessActivityFeed({ businessId }) {
  const [events, setEvents] = useState([])
  const [error, setError] = useState('')
  async function refresh() {
    try { setEvents(await api(`/api/businesses/${businessId}/activity?limit=50`)); setError('') }
    catch (cause) { setError(cause.message) }
  }
  useEffect(() => { setEvents([]); refresh() }, [businessId])
  return <section className="pos-panel business-activity-feed">
    <div className="profile-settings-heading"><div><span className="card-label">BUSINESS AUDIT TRAIL</span><h3>Recent activity</h3><p>Key actions are recorded for this business.</p></div><button type="button" className="small-action" onClick={refresh}>Refresh</button></div>
    {events.length ? <div className="business-activity-list">{events.map((item) => <article key={item.id}><div><strong>{item.summary}</strong><p>{item.eventType.replaceAll('_', ' ')} · {item.entityType.toLowerCase()} · {item.actorName}</p></div><time dateTime={item.occurredAt}>{new Date(item.occurredAt).toLocaleString()}</time></article>)}</div> : !error && <p className="empty-inline">No tracked activity yet.</p>}
    {error && <p className="store-error">{error}</p>}
  </section>
}
