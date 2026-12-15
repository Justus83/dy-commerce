import { useEffect, useState } from 'react'
import { api } from './api.js'

export default function PlatformAnalyticsTrends() {
  const [data, setData] = useState(null)
  const [health, setHealth] = useState(null)
  const [error, setError] = useState('')
  useEffect(() => { Promise.all([api('/api/platform/analytics/trends?days=30'), api('/api/platform/analytics/operations')]).then(([trends, operations]) => { setData(trends); setHealth(operations) }).catch((cause) => setError(cause.message)) }, [])
  if (error) return <p className="store-error">Platform analytics could not be loaded: {error}</p>
  if (!data) return <p>Loading platform activity trends…</p>
  const maxSales = Math.max(1, ...data.dailySales.map((day) => Number(day.count)))
  return <div className="platform-trend-panel">
    <h4>Platform trends · last {data.days} days</h4>
    {health && <section className="platform-operations-health"><strong>Operations and capacity watch</strong><div>{[['Overdue invoices', health.overdueInvoices], ['Failed emails', health.failedEmails], ['Pending M-Pesa', health.pendingMpesaPayments], ['Low-stock branch items', health.lowStockVariantBranches], ['Subscriptions ending in 14 days', health.subscriptionsExpiringIn14Days], ['Active businesses', health.activeBusinesses]].map(([label, value]) => <p key={label}>{label}<b>{Number(value).toLocaleString()}</b></p>)}</div></section>}
    <strong>Completed sales per active day</strong>
    {data.dailySales.length ? <div className="platform-trend-bars" aria-label="Completed sales by day">{data.dailySales.map((day) => <div key={day.day} title={`${day.day}: ${day.count} sales, ${Number(day.total).toLocaleString()} gross`}><span style={{ height: `${Math.max(5, Number(day.count) / maxSales * 100)}%` }} /><small>{day.day.slice(5)}</small></div>)}</div> : <p>No completed sales in this period.</p>}
    <div className="platform-trend-lists"><section><strong>Business types</strong>{data.businessTypes.map((item) => <p key={item.businessType}>{item.businessType.replaceAll('_', ' ')} <b>{item.businesses}</b></p>)}</section><section><strong>Top businesses by gross sales</strong>{data.topBusinesses.map((item) => <p key={item.businessId}>{item.businessName}<small>{item.completedSales} sales · {item.currency} {Number(item.total).toLocaleString()}</small></p>)}</section></div>
  </div>
}
