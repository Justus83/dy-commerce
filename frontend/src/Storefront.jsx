import { useEffect, useMemo, useState } from 'react'
import { api, session } from './api.js'
import WebsiteChat from './WebsiteChat.jsx'

export default function Storefront({ businessId }) {
  const [store, setStore] = useState(null)
  const [cart, setCart] = useState({})
  const [customer, setCustomer] = useState({ name: '', email: '', phone: '' })
  const [deliveryMethod, setDeliveryMethod] = useState('PICKUP')
  const [deliveryAddress, setDeliveryAddress] = useState('')
  const [branchId, setBranchId] = useState('')
  const [order, setOrder] = useState(null)
  const [tracking, setTracking] = useState('')
  const [mpesaPhone, setMpesaPhone] = useState('')
  const [payment, setPayment] = useState(null)
  const [paymentBusy, setPaymentBusy] = useState(false)
  const [productQuery, setProductQuery] = useState('')
  const [aiProductRequest, setAiProductRequest] = useState('')
  const [aiRecommendations, setAiRecommendations] = useState([])
  const [orderDraft, setOrderDraft] = useState(null)
  const [draftBusy, setDraftBusy] = useState(false)
  const [draftCartNotice, setDraftCartNotice] = useState('')
  const [compareRequest, setCompareRequest] = useState('')
  const [comparisonOffers, setComparisonOffers] = useState([])
  const [comparisonAnswer, setComparisonAnswer] = useState('')
  const [compareBusy, setCompareBusy] = useState(false)
  const [aiBusy, setAiBusy] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [account, setAccount] = useState(null)
  const [accountOrders, setAccountOrders] = useState([])
  const [customerNotifications, setCustomerNotifications] = useState([])
  const [showAccount, setShowAccount] = useState(false)
  const [preferredCategories, setPreferredCategories] = useState('')
  const [accountNotice, setAccountNotice] = useState('')
  const [preparedChatMessage, setPreparedChatMessage] = useState('')
  const [preparedVariantApplied, setPreparedVariantApplied] = useState(false)
  useEffect(() => { api(`/api/storefront/${businessId}${branchId ? `?branchId=${branchId}` : ''}`).then((data) => { setStore(data); if (!branchId) setBranchId(data.branches[0]?.id || ''); if (!data.pickupEnabled && data.deliveryEnabled) setDeliveryMethod('DELIVERY') }).catch((e) => setError(e.message)) }, [businessId, branchId])
  useEffect(() => { if (session.token()) Promise.all([api('/api/customer/account'), api('/api/customer/orders'), api('/api/customer/notifications')]).then(([profile, orders, notifications]) => { setAccount(profile); setAccountOrders(orders); setCustomerNotifications(notifications); setCustomer((v) => ({ ...v, name: profile.fullName, email: profile.email })); setPreferredCategories((profile.preferredCategories || []).join(', ')) }).catch(() => {}) }, [])
  useEffect(() => { setAiRecommendations([]); setDraftCartNotice('') }, [businessId, branchId])
  useEffect(() => {
    if (!store || preparedVariantApplied) return
    const params = new URLSearchParams(window.location.search)
    const variantId = params.get('variantId')
    const product = store.products.find((item) => item.variantId === variantId)
    if (product) {
      const quantity = Math.min(Math.max(1, Number(params.get('quantity') || 1)), Number(product.available) || 1)
      setCart((current) => ({ ...current, [variantId]: String(quantity) }))
      setDraftCartNotice(`${product.name} was added to a draft order. Review it before placing the order.`)
    }
    const question = params.get('ask')
    if (question) setPreparedChatMessage(question)
    setPreparedVariantApplied(true)
  }, [store, preparedVariantApplied])
  useEffect(() => {
    if (!order?.trackingToken || payment?.status !== 'PENDING') return undefined
    const timer = window.setInterval(() => api(`/api/storefront/${businessId}/orders/${order.trackingToken}/payment`).then(setPayment).catch(() => {}), 4000)
    return () => window.clearInterval(timer)
  }, [businessId, order?.trackingToken, payment?.status])
  const lines = useMemo(() => (store?.products || []).filter((p) => Number(cart[p.variantId]) > 0), [store, cart])
  const visibleProducts = useMemo(() => {
    const query = productQuery.trim().toLowerCase()
    return (store?.products || []).filter((p) => !query || `${p.name} ${p.description || ''} ${p.variant || ''} ${p.sku || ''} ${p.color || ''} ${p.size || ''}`.toLowerCase().includes(query))
  }, [store, productQuery])
  const subtotal = lines.reduce((sum, p) => sum + Number(p.price) * Number(cart[p.variantId]), 0)
  const shippingFee = deliveryMethod === 'DELIVERY' ? Number(store?.deliveryFee || 0) : 0
  const total = subtotal + shippingFee
  async function checkout(e) {
    e.preventDefault(); setBusy(true); setError('')
    try { const result = await api(`/api/storefront/${businessId}/orders`, { method: 'POST', body: { ...customer, branchId, deliveryMethod, deliveryAddress: deliveryMethod === 'DELIVERY' ? deliveryAddress : null, lines: lines.map((p) => ({ variantId: p.variantId, quantity: Number(cart[p.variantId]) })) } }); setOrder(result); setPayment(null); setTracking(result.trackingToken); setCart({}) }
    catch (cause) { setError(cause.message) } finally { setBusy(false) }
  }
  async function lookup(e) { e.preventDefault(); setError(''); try { setOrder(await api(`/api/storefront/${businessId}/orders/${tracking}`)) } catch (cause) { setError(cause.message) } }
  async function startMpesa(e) { e.preventDefault(); setPaymentBusy(true); setError(''); try { const result = await api(`/api/storefront/${businessId}/orders/${order.trackingToken}/mpesa`, { method: 'POST', body: { phoneNumber: mpesaPhone } }); setPayment(result) } catch (cause) { setError(cause.message) } finally { setPaymentBusy(false) } }
  async function startPesapal() {
    setPaymentBusy(true); setError('')
    try {
      const result = await api(`/api/storefront/${businessId}/orders/${order.trackingToken}/pesapal`, { method: 'POST', body: {} })
      window.location.assign(result.redirectUrl)
    } catch (cause) { setError(cause.message) } finally { setPaymentBusy(false) }
  }
  async function markCustomerNotification(item) { try { await api(`/api/customer/notifications/${item.id}/read`, { method: 'POST', body: {} }); setCustomerNotifications((rows) => rows.map((row) => row.id === item.id ? { ...row, readAt: new Date().toISOString() } : row)) } catch (cause) { setError(cause.message) } }
  async function saveCustomerPreferences(e) { e.preventDefault(); try { const value = await api('/api/customer/account/preferences', { method: 'PUT', body: { preferredCurrency: store?.currency || null, preferredCategories: preferredCategories.split(',').map((v) => v.trim()).filter(Boolean), communicationPreferences: {} } }); setAccount(value); setAccountNotice('Preferences saved.') } catch (cause) { setError(cause.message) } }
  async function compareAcrossStores(e) { e.preventDefault(); setCompareBusy(true); setError(''); try { const result = await api('/api/customer/assistant/compare', { method: 'POST', body: { request: compareRequest } }); setComparisonOffers(result.offers || []); setComparisonAnswer(result.answer || '') } catch (cause) { setError(cause.message) } finally { setCompareBusy(false) } }
  async function askForProducts(e) { e.preventDefault(); if (!branchId || !aiProductRequest.trim()) return; setAiBusy(true); setError(''); try { const result = await api(`/api/storefront/${businessId}/ai-recommendations`, { method: 'POST', body: { branchId, request: aiProductRequest.trim() } }); setAiRecommendations(result.recommendations || []) } catch (cause) { setError(cause.message) } finally { setAiBusy(false) } }
  async function prepareAssistantOrder() {
    if (!branchId || !aiProductRequest.trim()) return
    if (!customer.name.trim()) { setError('Enter your name in the order form before preparing an AI order.'); return }
    setDraftBusy(true); setError('')
    try {
      const result = await api('/api/customer/assistant/order-drafts', {
        method: 'POST',
        body: {
          businessId,
          branchId,
          request: aiProductRequest.trim(),
          name: customer.name,
          email: customer.email || null,
          phone: customer.phone || null,
          deliveryMethod,
          deliveryAddress: deliveryMethod === 'DELIVERY' ? deliveryAddress : null,
        },
      })
      setOrderDraft(result)
    } catch (cause) { setError(cause.message) } finally { setDraftBusy(false) }
  }
  async function approveAssistantOrder() {
    if (!orderDraft) return
    setDraftBusy(true); setError('')
    try {
      const result = await api(`/api/customer/assistant/order-drafts/${orderDraft.draftId}/approve`, {
        method: 'POST',
        body: { approvalToken: orderDraft.approvalToken },
      })
      setOrder(result)
      setTracking(result.trackingToken)
      setOrderDraft(null)
      setCart({})
      setPayment(null)
    } catch (cause) { setError(cause.message) } finally { setDraftBusy(false) }
  }
  function addRecommendedProduct(product) { setCart((current) => ({ ...current, [product.variantId]: String(Math.min(Number(current[product.variantId] || 0) + 1, Number(product.available))) })) }
  function prepareRecommendedOrder() {
    const next = { ...cart }
    let added = 0
    for (const product of aiRecommendations) {
      const available = Number(product.available) || 0
      const current = Number(next[product.variantId] || 0)
      if (available <= current) continue
      next[product.variantId] = String(Math.min(current + 1, available))
      added += 1
    }
    setCart(next)
    setDraftCartNotice(added ? `${added} suggested item${added === 1 ? '' : 's'} added to your draft order. Review quantities and details before placing it.` : 'Suggested items are already in your draft order or are no longer available.')
  }
  if (error && !store) return <main className="storefront"><p>{error}</p><a href="/">Business sign in</a></main>
  return <main className="storefront">
    <header className="storefront-header">{store?.logoUrl && <img src={store.logoUrl} alt="" />}<div><span>DY COMMERCE STORE</span><h1>{store?.name || 'Loading storeâ€¦'}</h1><p>{store?.email} {store?.phone}</p></div></header>
    {account && <section className="store-customer-account"><button type="button" className="small-action" onClick={() => setShowAccount(!showAccount)}>{account.fullName} ? My orders ({accountOrders.length})</button>{showAccount && <><form className="inline-form" onSubmit={saveCustomerPreferences}><label>Shopping interests<input value={preferredCategories} onChange={(e) => setPreferredCategories(e.target.value)} placeholder="Fashion, phones, groceries" /></label><button>Save preferences</button></form>{accountNotice && <p>{accountNotice}</p>}<div>{accountOrders.map((item) => <p key={item.id}><strong>{item.businessName}</strong> ? {item.orderNumber} ? {item.status} ? {item.currency} {Number(item.total).toFixed(2)}</p>)}{customerNotifications.map((item)=><p key={item.id}><strong>{item.title}</strong> ? {item.body} {!item.readAt&&<button type="button" onClick={()=>markCustomerNotification(item)}>Mark read</button>}</p>)}</div></>}</section>}
    {order && <section className="store-order-result"><h2>Order {order.orderNumber}</h2><p>Status: <strong>{order.status}</strong> Â· {store?.currency} {Number(order.total).toFixed(2)}</p><p>{order.deliveryMethod || "PICKUP"} Â· {order.message}</p><form onSubmit={startMpesa}><label>M-Pesa phone number<input type="tel" placeholder="07xx xxx xxx" value={mpesaPhone} onChange={(e) => setMpesaPhone(e.target.value)} required /></label><button disabled={paymentBusy}>{paymentBusy ? 'Sending promptâ€¦' : 'Pay with M-Pesa'}</button></form>{store?.currency === 'KES' && <button type="button" className="small-action" disabled={paymentBusy} onClick={startPesapal}>{paymentBusy ? 'Opening checkout…' : 'Pay by card or digital wallet'}</button>}{payment && <p className={`payment-state payment-${payment.status.toLowerCase()}`}>{payment.status === 'PENDING' ? 'Confirm the payment on your phone. Checking statusâ€¦' : payment.status === 'SUCCEEDED' ? `Payment confirmed${payment.receipt ? ` Â· receipt ${payment.receipt}` : ''}.` : payment.message || payment.status}</p>}<label>Tracking code<input value={tracking} onChange={(e) => setTracking(e.target.value)} /></label><button onClick={lookup}>Refresh order status</button></section>}
    <div className="store-layout"><section><h2>Products</h2><div className="store-ai-search"><strong>Ask the store assistant</strong><p>Get suggestions from products currently in stock at your selected branch. Add suggestions to a draft order, review it, and place it only when you approve.</p><form className="inline-form" onSubmit={askForProducts}><input maxLength={400} placeholder="e.g. I need a durable phone for travel" value={aiProductRequest} onChange={(event) => setAiProductRequest(event.target.value)} required/><button disabled={aiBusy || !branchId}>{aiBusy ? 'Findingâ€¦' : 'Find products'}</button></form>{aiRecommendations.length>0&&<div className="store-ai-recommendations">{aiRecommendations.map((item)=><article key={item.variantId}><div><strong>{item.name} Â· {item.variant}</strong><p>{item.description}</p><small>{store.currency} {Number(item.price).toFixed(2)} Â· {item.available} available</small></div><button type="button" onClick={()=>addRecommendedProduct(item)}>Add 1</button></article>)}    <button type="button" className="small-action" onClick={prepareRecommendedOrder}>Add suggestions to draft order</button><button type="button" className="primary-button" disabled={draftBusy || !branchId || !aiProductRequest.trim()} onClick={prepareAssistantOrder}>{draftBusy ? 'Preparing draft…' : 'Prepare AI order for approval'}</button>{draftCartNotice && <p role="status">{draftCartNotice}</p>}    </div>}</div>{orderDraft && <section className="store-ai-search"><strong>Review your AI order draft</strong><p>{orderDraft.message} This draft expires at {new Date(orderDraft.expiresAt).toLocaleTimeString()}.</p>{orderDraft.items.map((item) => <article className="store-ai-offer" key={item.variantId}><div><strong>{item.product} · {item.variant}</strong><small>{item.quantity} × {orderDraft.currency} {Number(item.unitPrice).toFixed(2)} = {orderDraft.currency} {Number(item.lineTotal).toFixed(2)}</small></div></article>)}<p><strong>Total: {orderDraft.currency} {Number(orderDraft.total).toFixed(2)}</strong>{orderDraft.shippingFee > 0 && ` (includes ${orderDraft.currency} ${Number(orderDraft.shippingFee).toFixed(2)} delivery)`}</p><button type="button" className="primary-button" disabled={draftBusy} onClick={approveAssistantOrder}>{draftBusy ? 'Submitting…' : 'Approve and place this order'}</button><button type="button" className="text-button" disabled={draftBusy} onClick={() => setOrderDraft(null)}>Discard draft</button></section>}<div className="store-ai-search"><strong>Compare offers across DY Commerce stores</strong><p>AI compares current public catalog items. Check the selected store and confirm any order yourself.</p><form className="inline-form" onSubmit={compareAcrossStores}><input maxLength={400} placeholder="e.g. compare affordable 128 GB phones" value={compareRequest} onChange={(e)=>setCompareRequest(e.target.value)} required/><button disabled={compareBusy}>{compareBusy?'Comparing?':'Compare offers'}</button></form>{comparisonAnswer&&<p>{comparisonAnswer}</p>}{comparisonOffers.map((offer)=><article className="store-ai-offer" key={offer.variantId}><div><strong>{offer.name} ? {offer.variant}</strong><p>{offer.reason}</p><small>{offer.businessName} ? {offer.currency} {Number(offer.price).toFixed(2)} ? {offer.available} available</small></div><a className="small-action" href={`/store/${offer.businessId}`}>Visit store</a></article>)}</div>{comparisonOffers.length > 0 && <section className="store-ai-search"><strong>Prepare an order or contact a seller</strong>{comparisonOffers.map((offer) => <article className="store-ai-offer" key={`assistant-${offer.variantId}`}><div><strong>{offer.name} · {offer.variant}</strong><small>{offer.businessName} · {offer.currency} {Number(offer.price).toFixed(2)}</small></div><span className="store-offer-actions"><a className="small-action" href={`/store/${offer.businessId}?variantId=${offer.variantId}&quantity=1`}>Prepare order</a><a className="text-button" href={`/store/${offer.businessId}?chat=1&ask=${encodeURIComponent(`Hi, I have a question about ${offer.name} (${offer.variant}). Is it available, and can you share more details?`)}`}>Ask seller</a></span></article>)}</section>}<label className="store-search">Find a product<input type="search" maxLength="120" placeholder="Search name, size, color, or SKU" value={productQuery} onChange={(e) => setProductQuery(e.target.value)} /></label><div className="store-product-grid">{visibleProducts.map((p) => <article className="store-product" key={p.variantId}><div>{p.imageUrl && <img className="store-product-image" src={p.imageUrl} alt={p.name} loading="lazy" />}<small>{[p.color,p.size,p.variant].filter(Boolean).join(' Â· ')}</small><h3>{p.name}</h3><p>{p.description}</p><strong>{store.currency} {Number(p.price).toFixed(2)}</strong><small>{p.available} available</small></div><label>Qty<input type="number" min="0" max={p.available} step="0.001" value={cart[p.variantId] || ''} onChange={(e) => setCart({ ...cart, [p.variantId]: e.target.value })} /></label></article>)}</div>{store?.products?.length > 0 && !visibleProducts.length && <p>No products match that search.</p>}{!store?.products?.length && <p>No products are currently available.</p>}</section>
      <form className="store-checkout" onSubmit={checkout}><h2>Your order</h2><p>Items {store?.currency} {subtotal.toFixed(2)}{shippingFee > 0 && <> + delivery {store?.currency} {shippingFee.toFixed(2)}</>} Â· Total {store?.currency} {total.toFixed(2)}</p><p>{lines.length} product types Â· {store?.currency} {total.toFixed(2)}</p><label>Pickup branch<select required value={branchId} onChange={(e) => { setBranchId(e.target.value); setCart({}) }}>{store?.branches.map((b) => <option value={b.id} key={b.id}>{b.name}</option>)}</select></label>{(store?.pickupEnabled || store?.deliveryEnabled) && <label>Fulfillment<select value={deliveryMethod} onChange={(e) => setDeliveryMethod(e.target.value)}>{store?.pickupEnabled && <option value="PICKUP">Pickup</option>}{store?.deliveryEnabled && <option value="DELIVERY">Delivery Â· {store?.currency} {Number(store?.deliveryFee || 0).toFixed(2)}</option>}</select></label>}{deliveryMethod === "DELIVERY" && <><label>Delivery address<textarea required maxLength="500" value={deliveryAddress} onChange={(e) => setDeliveryAddress(e.target.value)} /></label>{store?.deliveryInstructions && <small>{store.deliveryInstructions}</small>}</>}<label>Your name<input required maxLength="160" value={customer.name} onChange={(e) => setCustomer({ ...customer, name: e.target.value })} /></label><label>Email<input type="email" value={customer.email} onChange={(e) => setCustomer({ ...customer, email: e.target.value })} /></label><label>Phone<input value={customer.phone} onChange={(e) => setCustomer({ ...customer, phone: e.target.value })} /></label><button disabled={busy || !lines.length || !branchId}>{busy ? 'Placing orderâ€¦' : 'Place order'}</button>{error && <p className="store-error">{error}</p>}<small>Payment and fulfillment are confirmed by the store.</small></form></div>
    <WebsiteChat businessId={businessId} storefront initialMessage={preparedChatMessage} />
  </main>
}
