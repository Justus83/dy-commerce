import { useEffect, useMemo, useRef, useState } from 'react'
import {
  ArrowDownUp, ArrowRight, Building2, Check, ChevronDown, CircleHelp,
  Command, LogOut, Plus, ShieldCheck, Sparkles, Store, UserRound,
} from 'lucide-react'
import { api, session, uploadFile } from './api.js'
import PlatformTemplateManager from './PlatformTemplateManager.jsx'
import PlatformBillingManager from './PlatformBillingManager.jsx'
import BusinessDataTables from './BusinessDataTables.jsx'
import BusinessActivityFeed from './BusinessActivityFeed.jsx'
import PlatformAnalyticsTrends from './PlatformAnalyticsTrends.jsx'
import PersonalAssistantChat from './PersonalAssistantChat.jsx'
import MemberPermissionEditor from './MemberPermissionEditor.jsx'

function gramsAsUnit(grams, unit) {
  const factors = { kg: 0.001, g: 1, mg: 1000, lb: 1 / 453.59237, oz: 1 / 28.349523125 }
  return factors[unit] ? grams * factors[unit] : null
}

function App() {
  const [token, setToken] = useState(() => session.token())
  const [user, setUser] = useState(null)
  const [businesses, setBusinesses] = useState([])
  const [branches, setBranches] = useState([])
  const [members, setMembers] = useState([])
  const [settings, setSettings] = useState(null)
  const [storefrontEnabled, setStorefrontEnabled] = useState(false)
  const [storeDelivery, setStoreDelivery] = useState({ pickupEnabled: true, deliveryEnabled: false, deliveryFee: '0', instructions: '' })
  const [inventory, setInventory] = useState(null)
  const [inventoryRecalls, setInventoryRecalls] = useState([])
  const [activeBusinessId, setActiveBusinessId] = useState(() => session.activeBusinessId())
  const [authMode, setAuthMode] = useState('login')
  const [authForm, setAuthForm] = useState({ fullName: '', email: '', password: '' })
  const [businessName, setBusinessName] = useState('')
  const [newBusinessType, setNewBusinessType] = useState('GENERAL_RETAIL')
  const [branchName, setBranchName] = useState('')
  const [staffForm, setStaffForm] = useState({ email: '', role: 'CASHIER', branchIds: [] })
  const [categoryName, setCategoryName] = useState('')
  const [brandName, setBrandName] = useState('')
  const [supplierForm, setSupplierForm] = useState({ name: '', email: '', phone: '' })
  const [productForm, setProductForm] = useState({ categoryId: '', brandId: '', name: '', description: '', imageUrl: '', variantName: 'Standard', sku: '', barcode: '', costPrice: '0', sellingPrice: '0', lowStockLevel: '0', color: '', size: '', unitOfMeasure: 'each', batchTracked: false, serialTracked: false, warrantyMonths: 0, scaleBarcodePrefix: '', scalePlu: '', scaleBarcodeMode: 'WEIGHT' })
  const [stockForm, setStockForm] = useState({ branchId: '', variantId: '', movementType: 'RECEIVE', quantity: '', reason: '', supplierId: '', batchNumber: '', expiryDate: '', serialNumbers: '' })
  const [variantForm, setVariantForm] = useState({ productId: '', name: '', sku: '', barcode: '', costPrice: '0', sellingPrice: '0', lowStockLevel: '0', color: '', size: '', unitOfMeasure: 'each', batchTracked: false, serialTracked: false, warrantyMonths: 0, scaleBarcodePrefix: '', scalePlu: '', scaleBarcodeMode: 'WEIGHT' })
  const [posBranchId, setPosBranchId] = useState('')
  const [posSearch, setPosSearch] = useState('')
  const [scaleVariantId, setScaleVariantId] = useState('')
  const [scaleBaudRate, setScaleBaudRate] = useState('9600')
  const [scaleOutputUnit, setScaleOutputUnit] = useState('g')
  const [scaleReading, setScaleReading] = useState('')
  const [scaleConnected, setScaleConnected] = useState(false)
  const scalePortRef = useRef(null)
  const scaleReaderRef = useRef(null)
  const scaleStopRef = useRef(false)
  const [cart, setCart] = useState([])
  const [discountPercent, setDiscountPercent] = useState('0')
  const [cashTendered, setCashTendered] = useState('')
  const [posPaymentMethod, setPosPaymentMethod] = useState('CASH')
  const [posPaymentReference, setPosPaymentReference] = useState('')
  const [lastSale, setLastSale] = useState(null)
  const [restaurantTables, setRestaurantTables] = useState([])
  const [kitchenTickets, setKitchenTickets] = useState([])
  const [restaurantTabs, setRestaurantTabs] = useState([])
  const [tabKitchenTickets, setTabKitchenTickets] = useState([])
  const [selectedTabId, setSelectedTabId] = useState('')
  const [selectedTableId, setSelectedTableId] = useState('')
  const [restaurantTableName, setRestaurantTableName] = useState('')
  const [restaurantTableSeats, setRestaurantTableSeats] = useState('2')
  const [customers, setCustomers] = useState([])
  const [customerForm, setCustomerForm] = useState({ name: '', email: '', phone: '' })
  const [customerOrderForm, setCustomerOrderForm] = useState({ customerId: '', discountPercent: '0', shippingFee: '0', lines: [{ variantId: '', quantity: '1' }] })
  const [customerOrders, setCustomerOrders] = useState([])
  const [payments, setPayments] = useState([])
  const [recentSales, setRecentSales] = useState([])
  const [warrantyClaims, setWarrantyClaims] = useState([])
  const [businessReport, setBusinessReport] = useState(null)
  const [businessNotices, setBusinessNotices] = useState([])
  const [businessExpenses, setBusinessExpenses] = useState([])
  const [businessNotificationSettings, setBusinessNotificationSettings] = useState({ paymentAlerts: true, expenseAlerts: true, staffActivityAlerts: true })
  const [inAppNotifications, setInAppNotifications] = useState([])
  const [expenseBusy, setExpenseBusy] = useState(false)
  const [editingExpense, setEditingExpense] = useState(null)
  const [expenseCorrectionForm, setExpenseCorrectionForm] = useState({ branchId: '', category: '', description: '', amount: '', paymentMethod: 'CASH', reference: '', spentOn: '', reason: '' })
  const [expenseForm, setExpenseForm] = useState({ branchId: '', category: '', description: '', amount: '', paymentMethod: 'CASH', reference: '', spentOn: new Date().toISOString().slice(0, 10) })
  const [platformOverview, setPlatformOverview] = useState(null)
  const [platformHealth, setPlatformHealth] = useState(null)
  const [platformAnalytics, setPlatformAnalytics] = useState(null)
  const [platformUsers, setPlatformUsers] = useState([])
  const [businessPlan, setBusinessPlan] = useState(null)
  const [subscriptionInvoices, setSubscriptionInvoices] = useState([])
  const [subscriptionContact, setSubscriptionContact] = useState({ firstName: '', lastName: '', email: '', phone: '' })
  const [subscriptionPaymentBusy, setSubscriptionPaymentBusy] = useState('')
  const [assistantQuestion, setAssistantQuestion] = useState('')
  const [assistantAnswer, setAssistantAnswer] = useState('')
  const [assistantBusy, setAssistantBusy] = useState(false)
  const [assistantHistory, setAssistantHistory] = useState([])
  const [posConfiguration, setPosConfiguration] = useState({ layout: 'BALANCED', denseTiles: false, showScaleTools: true, showStockCounts: true, searchHint: 'Search or scan products' })
  const [posAiRequest, setPosAiRequest] = useState('')
  const [posAiProposal, setPosAiProposal] = useState(null)
  const [posAiBusy, setPosAiBusy] = useState(false)
  const [posTemplates, setPosTemplates] = useState([])
  const [conversations, setConversations] = useState([])
  const [messagingChannels, setMessagingChannels] = useState([])
  const [messagingForm, setMessagingForm] = useState({ channel: 'WHATSAPP', externalAccountId: '', accessToken: '', appSecret: '', verifyToken: '' })
  const [conversationForm, setConversationForm] = useState({ channel: 'INTERNAL', contactName: '', externalContactId: '', initialMessage: '' })
  const [communicationPreferences, setCommunicationPreferences] = useState({ communicationStyle: 'Helpful, concise, and warm', boundaries: 'Do not invent prices, stock, promises, policies, or order status. Ask staff for help when unsure.', autoReplyEnabled: false, autoReplyLimitPerHour: 20 })
  const [draftReplyBusy, setDraftReplyBusy] = useState(false)
  const [personalAiPreferences, setPersonalAiPreferences] = useState({ communicationStyle: 'Clear, natural, and respectful', boundaries: 'Do not make commitments, invent facts, or send messages. Return a draft for me to review.' })
  const [personalDraftRequest, setPersonalDraftRequest] = useState({ channel: 'Email', recipient: '', intent: '', context: '' })
  const [personalDraft, setPersonalDraft] = useState('')
  const [personalAiBusy, setPersonalAiBusy] = useState(false)
  const [emailNotificationsEnabled, setEmailNotificationsEnabled] = useState(false)
  const [selectedConversation, setSelectedConversation] = useState(null)
  const [conversationMessages, setConversationMessages] = useState([])
  const [conversationReply, setConversationReply] = useState('')
  const [mpesaSettings, setMpesaSettings] = useState(null)
  const [mpesaPendingPayments, setMpesaPendingPayments] = useState([])
  const [mpesaRefundCandidates, setMpesaRefundCandidates] = useState([])
  const [mpesaReversals, setMpesaReversals] = useState([])
  const [mpesaForm, setMpesaForm] = useState({ environment: 'SANDBOX', shortcode: '', consumerKey: '', consumerSecret: '', passkey: '', initiatorName: '', securityCredential: '' })
  const [warrantyForm, setWarrantyForm] = useState({ serialNumber: '', issue: '' })
  const [purchaseForm, setPurchaseForm] = useState({ supplierId: '', lines: [{ variantId: '', quantity: '1', unitCost: '0', batchNumber: '', expiryDate: '', serialNumbers: '' }] })
  const [pendingPurchase, setPendingPurchase] = useState(null)
  const [purchaseReceiptLines, setPurchaseReceiptLines] = useState([])
  const [purchaseOrders, setPurchaseOrders] = useState([])
  const [showCreate, setShowCreate] = useState(false)
  const [loading, setLoading] = useState(false)
  const [imageUploading, setImageUploading] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const activeBusiness = useMemo(
    () => businesses.find((business) => business.id === activeBusinessId) || null,
    [businesses, activeBusinessId],
  )
  const posTotals = useMemo(() => {
    const discount = Number(discountPercent || 0)
    const taxRate = Number(settings?.taxRate || 0)
    const lines = cart.map((line) => {
      const gross = Math.round(line.unitPrice * line.quantity * 100) / 100
      const lineDiscount = Math.round(gross * discount) / 100
      const tax = Math.round((gross - lineDiscount) * taxRate) / 100
      return { ...line, gross, discount: lineDiscount, tax, total: gross - lineDiscount + tax }
    })
    return lines.reduce((total, line) => ({ subtotal: total.subtotal + line.gross, discount: total.discount + line.discount, tax: total.tax + line.tax, total: total.total + line.total }), { subtotal: 0, discount: 0, tax: 0, total: 0 })
  }, [cart, discountPercent, settings?.taxRate])
  const posResults = useMemo(() => {
    const term = posSearch.trim().toLowerCase()
    return (inventory?.products || []).flatMap((product) => product.variants.map((variant) => ({ product, variant,
      available: Number(variant.stock.find((item) => item.branchId === posBranchId)?.quantity || 0) })))
      .filter(({ product, variant, available }) => available > 0 && (!term || `${product.name} ${product.categoryName || ''} ${product.brandName || ''} ${variant.name} ${variant.color || ''} ${variant.size || ''} ${variant.sku} ${variant.barcode || ''}`.toLowerCase().includes(term)))
  }, [inventory, posBranchId, posSearch])

  useEffect(() => {
    if (!token) return
    let cancelled = false
    setLoading(true)
    Promise.all([api('/api/auth/me'), api('/api/businesses')])
      .then(([currentUser, items]) => {
        if (cancelled) return
        setUser(currentUser)
        setBusinesses(items)
        const saved = session.activeBusinessId()
        const next = items.some((item) => item.id === saved) ? saved : (items[0]?.id || null)
        setActiveBusinessId(next)
        if (next) session.setActiveBusinessId(next)
        else window.sessionStorage.removeItem('dy.activeBusinessId')
      })
      .catch((cause) => {
        if (!cancelled) {
          if (cause.status === 401) signOut()
          else setError(cause.message)
        }
      })
      .finally(() => !cancelled && setLoading(false))
    return () => { cancelled = true }
  }, [token])

  useEffect(() => {
    if (!token) { setPlatformOverview(null); setPlatformHealth(null); setPlatformAnalytics(null); setPlatformUsers([]); return }
    api('/api/platform/overview').then(setPlatformOverview).catch(() => setPlatformOverview(null))
    api('/api/platform/health').then(setPlatformHealth).catch(() => setPlatformHealth(null))
    api('/api/platform/analytics').then(setPlatformAnalytics).catch(() => setPlatformAnalytics(null))
    api('/api/platform/users').then(setPlatformUsers).catch(() => setPlatformUsers([]))
  }, [token])

  useEffect(() => {
    if (!token || !activeBusinessId) { setBranches([]); setMembers([]); setSettings(null); setInventory(null); return }
    let cancelled = false
    const role = businesses.find((item) => item.id === activeBusinessId)?.role
    const requests = [api(`/api/businesses/${activeBusinessId}/branches`), api(`/api/businesses/${activeBusinessId}/inventory`), api(`/api/businesses/${activeBusinessId}/settings`)]
    if (['OWNER','ADMINISTRATOR','MANAGER'].includes(role)) requests.push(api(`/api/businesses/${activeBusinessId}/members`))
    Promise.all(requests).then((results) => {
      if (!cancelled) {
        setBranches(results[0]); setInventory(results[1])
        setSettings(results[2])
        setMembers(['OWNER','ADMINISTRATOR','MANAGER'].includes(role) ? results[3] : [])
      }
    }).catch((cause) => { if (!cancelled) setError(cause.message) })
    return () => { cancelled = true }
  }, [token, activeBusinessId, businesses])

  useEffect(() => {
    if (!token || !activeBusinessId) { setBusinessReport(null); setBusinessNotices([]); setBusinessExpenses([]); return }
    if (activeBusiness?.role !== 'OWNER' && !posBranchId) return
    const to = new Date().toISOString().slice(0, 10)
    const fromDate = new Date(); fromDate.setDate(fromDate.getDate() - 29)
    const from = fromDate.toISOString().slice(0, 10)
    const branchQuery = activeBusiness?.role !== 'OWNER' && posBranchId ? `&branchId=${posBranchId}` : ''
    const requests = [api(`/api/businesses/${activeBusinessId}/reports/summary?from=${from}&to=${to}${branchQuery}`), api(`/api/businesses/${activeBusinessId}/notifications`)]
    if (['OWNER','MANAGER'].includes(activeBusiness?.role)) requests.push(api(`/api/businesses/${activeBusinessId}/expenses?from=${from}&to=${to}${branchQuery}`))
    Promise.all(requests).then(([report, notices, expenses]) => { setBusinessReport(report); setBusinessNotices(notices); setBusinessExpenses(expenses || []) }).catch(() => {})
  }, [token, activeBusinessId, posBranchId, activeBusiness?.role])

  useEffect(() => {
    if (!token || !activeBusinessId || !['OWNER','MANAGER'].includes(activeBusiness?.role)) { setInAppNotifications([]); setBusinessNotificationSettings({ paymentAlerts: true, expenseAlerts: true, staffActivityAlerts: true }); return }
    api(`/api/businesses/${activeBusinessId}/notification-events`).then(setInAppNotifications).catch(() => setInAppNotifications([]))
    if (activeBusiness.role === 'OWNER') api(`/api/businesses/${activeBusinessId}/notification-settings`).then(setBusinessNotificationSettings).catch(() => {})
  }, [token, activeBusinessId, activeBusiness?.role])

  useEffect(() => {
    if (!token || !activeBusinessId) { setAssistantHistory([]); return }
    api(`/api/businesses/${activeBusinessId}/assistant/history`).then(setAssistantHistory).catch(() => setAssistantHistory([]))
  }, [token, activeBusinessId, activeBusiness?.role])

  useEffect(() => {
    if (token) api('/api/personal-assistant/preferences').then(setPersonalAiPreferences).catch(() => {})
  }, [token])

  useEffect(() => {
    if (!token || !activeBusinessId) { setPosConfiguration({ layout: 'BALANCED', denseTiles: false, showScaleTools: true, showStockCounts: true, searchHint: 'Search or scan products' }); setPosAiProposal(null); return }
    api(`/api/businesses/${activeBusinessId}/ai-builders/pos`).then(setPosConfiguration).catch(() => {})
    api('/api/templates/POS').then(setPosTemplates).catch(() => setPosTemplates([]))
    setPosAiProposal(null)
  }, [token, activeBusinessId])

  useEffect(() => {
    if (token && activeBusinessId && businesses.find((item) => item.id === activeBusinessId)?.role === 'OWNER')
      api(`/api/storefront/${activeBusinessId}/enabled`).then(setStorefrontEnabled).catch(() => setStorefrontEnabled(false))
  }, [token, activeBusinessId, businesses])

  useEffect(() => {
    if (!token || !activeBusinessId || !['OWNER','MANAGER'].includes(activeBusiness?.role)) { setInventoryRecalls([]); return }
    api(`/api/businesses/${activeBusinessId}/inventory/recalls`).then(setInventoryRecalls).catch(() => setInventoryRecalls([]))
  }, [token, activeBusinessId, activeBusiness?.role])

  useEffect(() => {
    if (token && activeBusinessId && activeBusiness?.role === 'OWNER') api(`/api/storefront/${activeBusinessId}/delivery-settings`).then((value) => setStoreDelivery({ ...value, deliveryFee: String(value.deliveryFee) })).catch(() => {})
  }, [token, activeBusinessId, activeBusiness?.role])

  useEffect(() => {
    if (!token || !activeBusinessId || !['OWNER','MANAGER'].includes(activeBusiness?.role)) { setMpesaSettings(null);setMpesaPendingPayments([]);setMpesaRefundCandidates([]);setMpesaReversals([]);return }
    api(`/api/businesses/${activeBusinessId}/mpesa-payments/pending`).then(setMpesaPendingPayments).catch(()=>setMpesaPendingPayments([]))
    api(`/api/businesses/${activeBusinessId}/mpesa-payments/refundable`).then(setMpesaRefundCandidates).catch(()=>setMpesaRefundCandidates([]))
    api(`/api/businesses/${activeBusinessId}/mpesa-reversals`).then(setMpesaReversals).catch(()=>setMpesaReversals([]))
    if(activeBusiness.role==='OWNER')api(`/api/businesses/${activeBusinessId}/mpesa-settings`).then((value) => { setMpesaSettings(value); setMpesaForm((form) => ({ ...form, environment: value.environment, shortcode: value.shortcode, initiatorName: value.initiatorName || '' })) }).catch(() => setMpesaSettings(null))
  }, [token, activeBusinessId, activeBusiness?.role])

  useEffect(() => {
    setPosBranchId((current) => branches.some((branch) => branch.id === current) ? current : (branches[0]?.id || ''))
    setCart([]); setLastSale(null); setCashTendered(''); setPosSearch(''); setSelectedTableId('')
  }, [activeBusinessId, branches])

  useEffect(() => {
    if (!activeBusinessId || !posBranchId || settings?.businessType !== 'RESTAURANT') { setRestaurantTables([]); setKitchenTickets([]); setRestaurantTabs([]); setTabKitchenTickets([]); setSelectedTabId(''); return }
    let cancelled = false
    Promise.all([
      api(`/api/businesses/${activeBusinessId}/restaurant/tables?branchId=${posBranchId}`),
      api(`/api/businesses/${activeBusinessId}/restaurant/kitchen?branchId=${posBranchId}`),
      api(`/api/businesses/${activeBusinessId}/restaurant/tabs?branchId=${posBranchId}`),
      api(`/api/businesses/${activeBusinessId}/restaurant/tab-kitchen?branchId=${posBranchId}`),
    ]).then(([items, tickets, tabs, tabTickets]) => {
      if (cancelled) return
      setRestaurantTables(items)
      setKitchenTickets(tickets)
      setRestaurantTabs(tabs)
      setTabKitchenTickets(tabTickets)
      setSelectedTableId((current) => items.some((table) => table.id === current) ? current : (items.find((table) => table.active)?.id || ''))
    }).catch((cause) => { if (!cancelled) setError(cause.message) })
    return () => { cancelled = true }
  }, [activeBusinessId, posBranchId, settings?.businessType])

  useEffect(() => {
    if (!token || !activeBusinessId) { setCustomers([]); setCustomerOrders([]); setPayments([]); setPurchaseOrders([]); setRecentSales([]); setWarrantyClaims([]); return }
    let cancelled = false
    Promise.all([
      api(`/api/businesses/${activeBusinessId}/customers`),
      api(`/api/businesses/${activeBusinessId}/orders`),
      api(`/api/businesses/${activeBusinessId}/payments`),
      api(`/api/businesses/${activeBusinessId}/purchase-orders`),
      api(`/api/businesses/${activeBusinessId}/sales`),
      api(`/api/businesses/${activeBusinessId}/warranty-claims`),
    ]).then(([customerItems, orderItems, paymentItems, purchaseItems, saleItems, warrantyItems]) => {
      if (!cancelled) { setCustomers(customerItems); setCustomerOrders(orderItems); setPayments(paymentItems); setPurchaseOrders(purchaseItems); setRecentSales(saleItems); setWarrantyClaims(warrantyItems) }
    }).catch((cause) => { if (!cancelled) setError(cause.message) })
    return () => { cancelled = true }
  }, [token, activeBusinessId])

  useEffect(() => { if (token) api('/api/notifications/email-preferences').then((value) => setEmailNotificationsEnabled(value.emailEnabled)).catch(() => setEmailNotificationsEnabled(false)) }, [token])

  useEffect(() => { if (!token || !activeBusinessId || !['OWNER','MANAGER'].includes(activeBusiness?.role)) { setBusinessPlan(null); setSubscriptionInvoices([]); return } Promise.all([api(`/api/businesses/${activeBusinessId}/subscription`), api(`/api/businesses/${activeBusinessId}/subscription/invoices`)]).then(([plan, invoices]) => { setBusinessPlan(plan); setSubscriptionInvoices(invoices) }).catch(() => { setBusinessPlan(null); setSubscriptionInvoices([]) }) }, [token, activeBusinessId, activeBusiness?.role])

  useEffect(() => {
    if (!token || !activeBusinessId) { setConversations([]); setMessagingChannels([]); return }
    if (['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) api(`/api/businesses/${activeBusinessId}/messaging-channels`).then(setMessagingChannels).catch(() => setMessagingChannels([]))
    const loadConversations = () => api(`/api/businesses/${activeBusinessId}/conversations`).then(setConversations).catch(() => setConversations([]))
    loadConversations(); const timer = window.setInterval(loadConversations, 20000); return () => window.clearInterval(timer)
  }, [token, activeBusinessId, activeBusiness?.role])

  useEffect(() => {
    if (!token || !activeBusinessId || !['OWNER','MANAGER'].includes(activeBusiness?.role)) return
    api(`/api/businesses/${activeBusinessId}/ai-builders/communication-preferences`).then(setCommunicationPreferences).catch(() => {})
  }, [token, activeBusinessId, activeBusiness?.role])

  async function cancelSubscription(cancel) { try { const plan = await api(`/api/businesses/${activeBusinessId}/subscription/${cancel ? 'cancel' : 'resume'}`, { method: 'PUT', body: {} }); setBusinessPlan(plan) } catch (cause) { setError(cause.message) } }
  async function startSubscriptionPayment(invoiceId) { setError(''); setSubscriptionPaymentBusy(invoiceId); try { const result = await api(`/api/businesses/${activeBusinessId}/subscription/invoices/${invoiceId}/pesapal`, { method: 'POST', body: subscriptionContact }); window.location.assign(result.redirectUrl) } catch (cause) { setError(cause.message) } finally { setSubscriptionPaymentBusy('') } }

  async function setPlatformUserStatus(item, status) { const reason = status === 'SUSPENDED' ? window.prompt(`Reason for suspending ${item.email}`) : ''; if (status === 'SUSPENDED' && !reason?.trim()) return; try { const updated = await api(`/api/platform/users/${item.id}/status`, { method: 'PUT', body: { status, reason } }); setPlatformUsers((rows) => rows.map((row) => row.id === item.id ? updated : row)) } catch (cause) { setError(cause.message) } }
  async function setPlatformBusinessStatus(item, status) { const reason = status === 'SUSPENDED' || status === 'ARCHIVED' ? window.prompt(`Reason for ${status.toLowerCase()} ${item.name}`) : ''; if (status !== 'ACTIVE' && !reason?.trim()) return; try { await api(`/api/platform/businesses/${item.id}/status`, { method: 'PUT', body: { status, reason } }); setPlatformOverview((value) => ({ ...value, recentBusinesses: value.recentBusinesses.map((row) => row.id === item.id ? { ...row, status } : row) })) } catch (cause) { setError(cause.message) } }

  async function submitAuth(event) {
    event.preventDefault()
    setError('')
    setNotice('')
    setLoading(true)
    try {
      const endpoint = authMode === 'register' ? '/api/auth/register' : '/api/auth/login'
      const payload = await api(endpoint, { method: 'POST', body: authForm })
      session.setToken(payload.accessToken)
      setUser(payload.user)
      setToken(payload.accessToken)
      setAuthForm({ fullName: '', email: '', password: '' })
    } catch (cause) {
      setError(cause.message)
    } finally {
      setLoading(false)
    }
  }

  async function createBusiness(event) {
    event.preventDefault()
    if (!businessName.trim()) return
    setError('')
    setLoading(true)
    try {
      const created = await api('/api/businesses', { method: 'POST', body: { name: businessName.trim(), businessType: newBusinessType } })
      let aiSetupReady = false
      let aiTablesReady = false
      try { await api(`/api/businesses/${created.id}/ai-builders/setup`, { method: 'POST', body: {} }); aiSetupReady = true } catch (setupError) { console.info('AI setup skipped; type-specific starter setup remains ready.', setupError.message) }
      try { await api(`/api/businesses/${created.id}/data-tables/generate`, { method: 'POST', body: {} }); aiTablesReady = true } catch (tableError) { console.info('AI table setup skipped; business-specific starter tables remain ready.', tableError.message) }
      setBusinesses((current) => [...current, created])
      selectBusiness(created.id)
      setBusinessName('')
      setNewBusinessType('GENERAL_RETAIL')
      setShowCreate(false)
      setNotice(aiSetupReady || aiTablesReady ? `${created.name} is ready. AI prepared ${aiSetupReady ? 'POS and website drafts' : 'business tables'}${aiSetupReady && aiTablesReady ? ' and business tables' : ''} for you to review.` : `${created.name} is ready with a ${newBusinessType.toLowerCase().replace('_',' ')} POS, website and starter tables. Add your OpenAI API key for AI-personalized setup.`)
    } catch (cause) {
      setError(cause.message)
    } finally {
      setLoading(false)
    }
  }

  async function createBranch(event) {
    event.preventDefault()
    if (!branchName.trim() || !activeBusinessId) return
    setError(''); setLoading(true)
    try {
      const created = await api(`/api/businesses/${activeBusinessId}/branches`, { method: 'POST', body: { name: branchName.trim() } })
      setBranches((current) => [...current, created].sort((a, b) => a.name.localeCompare(b.name)))
      setInventory(await api(`/api/businesses/${activeBusinessId}/inventory`))
      setBranchName(''); setNotice(`${created.name} branch created.`)
    } catch (cause) { setError(cause.message) } finally { setLoading(false) }
  }

  async function addStaff(event) {
    event.preventDefault()
    if (!activeBusinessId) return
    setError(''); setLoading(true)
    try {
      try { const created = await api(`/api/businesses/${activeBusinessId}/members`, { method: 'POST', body: staffForm }); setMembers((current) => [...current, created]); setStaffForm({ email: '', role: 'CASHIER', branchIds: [] }); setNotice(`${created.fullName} was added to ${activeBusiness.name}.`) } catch (cause) { if (cause.status !== 404) throw cause; const invite = await api(`/api/businesses/${activeBusinessId}/invitations`, { method: 'POST', body: staffForm }); setStaffForm({ email: '', role: 'CASHIER', branchIds: [] }); setNotice(`Invitation link for ${invite.email}: ${window.location.origin}/invite?token=${invite.token}`) }
    } catch (cause) { setError(cause.message) } finally { setLoading(false) }
  }

  async function removeStaffMember(member) { if (!window.confirm(`Remove ${member.fullName} from ${activeBusiness.name}?`)) return; try { await api(`/api/businesses/${activeBusinessId}/members/${member.id}`, { method: 'DELETE' }); setMembers((rows) => rows.filter((row) => row.id !== member.id)); setNotice(`${member.fullName} was removed from the business.`) } catch (cause) { setError(cause.message) } }

  async function saveEmailPreference(event) { event.preventDefault(); try { const value = await api('/api/notifications/email-preferences', { method: 'PUT', body: { emailEnabled: emailNotificationsEnabled } }); setEmailNotificationsEnabled(value.emailEnabled); setNotice('Email notification preference saved.') } catch (cause) { setError(cause.message) } }

  async function archiveCurrentBusiness() { if (!window.confirm(`Archive ${activeBusiness.name}? Its store and business operations will become unavailable.`)) return; try { await api(`/api/businesses/${activeBusinessId}/archive`, { method: 'PUT', body: {} }); const remaining = businesses.filter((item) => item.id !== activeBusinessId); setBusinesses(remaining); setActiveBusinessId(remaining[0]?.id || ''); session.setActiveBusinessId(remaining[0]?.id || ''); setNotice(`${activeBusiness.name} was archived.`) } catch (cause) { setError(cause.message) } }

  async function saveSettings(event) {
    event.preventDefault()
    if (!activeBusinessId || !settings) return
    setError(''); setLoading(true)
    try {
      const saved = await api(`/api/businesses/${activeBusinessId}/settings`, {
        method: 'PUT', body: { ...settings, taxRate: Number(settings.taxRate) },
      })
      setSettings(saved)
      setBusinesses((current) => current.map((item) => item.id === saved.businessId ? { ...item, name: saved.name } : item))
      setNotice('Business profile and settings saved.')
    } catch (cause) { setError(cause.message) } finally { setLoading(false) }
  }

  async function toggleStorefront() {
    try {
      const enabled = await api(`/api/storefront/${activeBusinessId}/enabled`, { method: 'PUT', body: { enabled: !storefrontEnabled } })
      setStorefrontEnabled(enabled)
      setNotice(enabled ? `Store is live at ${window.location.origin}/store/${activeBusinessId}` : 'Online store disabled.')
    } catch (cause) { setError(cause.message) }
  }

  async function saveStoreDelivery(event) {
    event.preventDefault()
    try { const saved = await api(`/api/storefront/${activeBusinessId}/delivery-settings`, { method: 'PUT', body: { ...storeDelivery, deliveryFee: Number(storeDelivery.deliveryFee) } }); setStoreDelivery({ ...saved, deliveryFee: String(saved.deliveryFee) }); setNotice('Online store fulfillment options saved.') }
    catch (cause) { setError(cause.message) }
  }

  async function saveMpesaSettings(event) {
    event.preventDefault()
    try {
      const saved = await api(`/api/businesses/${activeBusinessId}/mpesa-settings`, { method: 'PUT', body: mpesaForm })
      setMpesaSettings(saved); setMpesaForm({ environment: saved.environment, shortcode: saved.shortcode, consumerKey: '', consumerSecret: '', passkey: '', initiatorName: saved.initiatorName || '', securityCredential: '' })
      setNotice('M-Pesa credentials saved encrypted for this business.')
    } catch (cause) { setError(cause.message) }
  }

  async function reconcileMpesaPayment(payment){
    try{
      const result=await api(`/api/businesses/${activeBusinessId}/mpesa-payments/${payment.id}/reconcile`,{method:'POST'})
      setNotice(result.message||`M-Pesa status: ${result.status}.`)
      if(result.status!=='PENDING')setMpesaPendingPayments((current)=>current.filter((item)=>item.id!==payment.id))
      else api(`/api/businesses/${activeBusinessId}/mpesa-payments/pending`).then(setMpesaPendingPayments).catch(()=>{})
      api(`/api/businesses/${activeBusinessId}/orders`).then(setCustomerOrders).catch(()=>{});api(`/api/businesses/${activeBusinessId}/payments`).then(setPayments).catch(()=>{})
    }catch(cause){setError(cause.message)}
  }

  async function refundMpesaPayment(payment){
    if(!window.confirm(`Request a full Daraja reversal of ${settings?.currency || 'KES'} ${Number(payment.amount).toFixed(2)} for order ${payment.orderNumber}? The request cannot be repeated while Daraja processes it.`))return
    try{const result=await api(`/api/businesses/${activeBusinessId}/mpesa-payments/${payment.id}/refund`,{method:'POST'});setNotice(`Daraja reversal submitted for ${result.orderNumber}. Status: ${result.status}. The refund is complete only after Daraja confirms it.`);setMpesaRefundCandidates((current)=>current.filter((item)=>item.id!==payment.id));api(`/api/businesses/${activeBusinessId}/mpesa-reversals`).then(setMpesaReversals).catch(()=>{});api(`/api/businesses/${activeBusinessId}/payments`).then(setPayments).catch(()=>{})}catch(cause){setError(cause.message);api(`/api/businesses/${activeBusinessId}/mpesa-reversals`).then((items)=>{setMpesaReversals(items);const pendingIds=new Set(items.map((item)=>item.paymentId));setMpesaRefundCandidates((current)=>current.filter((item)=>!pendingIds.has(item.id))) }).catch(()=>{})}
  }

  async function askBusinessAssistant(event) {
    event.preventDefault()
    if (!activeBusinessId || !assistantQuestion.trim()) return
    setAssistantBusy(true); setAssistantAnswer(''); setError('')
    try {
      const result = await api(`/api/businesses/${activeBusinessId}/assistant/chat`, { method: 'POST', body: { question: assistantQuestion.trim() } })
      setAssistantAnswer(result.answer)
      api(`/api/businesses/${activeBusinessId}/assistant/history`).then(setAssistantHistory).catch(() => {})
    } catch (cause) { setError(cause.message) } finally { setAssistantBusy(false) }
  }

  async function generatePosProposal(event) {
    event.preventDefault(); setPosAiBusy(true); setError('')
    try { const result = await api(`/api/businesses/${activeBusinessId}/ai-builders/pos/proposals`, { method: 'POST', body: { request: posAiRequest } }); setPosAiProposal(result); setNotice(result.message) }
    catch (cause) { setError(cause.message) } finally { setPosAiBusy(false) }
  }

  async function applyPlatformPosTemplate(code) { const item = posTemplates.find((value) => value.code === code); if (!item) return; try { const saved = await api(`/api/businesses/${activeBusinessId}/ai-builders/pos`, { method: 'PUT', body: JSON.parse(item.configurationJson) }); setPosConfiguration(saved); setNotice(`${item.name} layout applied.`) } catch (cause) { setError(cause.message) } }

  async function applyPosProposal() {
    if (!posAiProposal?.configuration) return
    setPosAiBusy(true); setError('')
    try { const saved = await api(`/api/businesses/${activeBusinessId}/ai-builders/pos`, { method: 'PUT', body: posAiProposal.configuration }); if (!saved.showScaleTools && scaleConnected) await disconnectSerialScale(); setPosConfiguration(saved); setPosAiProposal(null); setPosAiRequest(''); setNotice('POS display configuration saved for this business.') }
    catch (cause) { setError(cause.message) } finally { setPosAiBusy(false) }
  }

  async function saveMessagingChannel(event) {
    event.preventDefault(); setError('')
    try { setMessagingChannels(await api(`/api/businesses/${activeBusinessId}/messaging-channels`, { method: 'PUT', body: messagingForm })); setMessagingForm({ ...messagingForm, accessToken: '', appSecret: '', verifyToken: '' }); setNotice('Official messaging channel credentials saved securely.') }
    catch (cause) { setError(cause.message) }
  }
  async function disconnectMessagingChannel(channel) { try { setMessagingChannels(await api(`/api/businesses/${activeBusinessId}/messaging-channels/${channel}`, { method: 'DELETE' })); setNotice(`${channel} disconnected.`) } catch (cause) { setError(cause.message) } }

  async function createConversation(event) {
    event.preventDefault()
    try { const item = await api(`/api/businesses/${activeBusinessId}/conversations`, { method: 'POST', body: conversationForm }); setConversations((current) => [item, ...current]); setConversationForm({ channel: 'INTERNAL', contactName: '', externalContactId: '', initialMessage: '' }) }
    catch (cause) { setError(cause.message) }
  }

  async function setConversationMode(conversation, mode) {
    try { const item = await api(`/api/businesses/${activeBusinessId}/conversations/${conversation.id}/control`, { method: 'PUT', body: { mode } }); setConversations((current) => current.map((entry) => entry.id === item.id ? item : entry)); setSelectedConversation((current) => current?.id === item.id ? item : current) }
    catch (cause) { setError(cause.message) }
  }

  async function openConversation(conversation) {
    setSelectedConversation(conversation)
    try { setConversationMessages(await api(`/api/businesses/${activeBusinessId}/conversations/${conversation.id}/messages`)) }
    catch (cause) { setError(cause.message) }
  }

  async function sendConversationReply(event) {
    event.preventDefault()
    if (!selectedConversation || !conversationReply.trim()) return
    try {
      const message = await api(`/api/businesses/${activeBusinessId}/conversations/${selectedConversation.id}/messages`, { method: 'POST', body: { body: conversationReply.trim() } })
      setConversationMessages((current) => [...current, message]); setConversationReply('')
    } catch (cause) { setError(cause.message) }
  }

  async function saveCommunicationPreferences(event) {
    event.preventDefault()
    try { setCommunicationPreferences(await api(`/api/businesses/${activeBusinessId}/ai-builders/communication-preferences`, { method: 'PUT', body: communicationPreferences })); setNotice('Communication style and boundaries saved for this business.') }
    catch (cause) { setError(cause.message) }
  }

  async function draftConversationReply() {
    if (!selectedConversation || selectedConversation.status !== 'HUMAN') return
    setDraftReplyBusy(true); setError('')
    try { const result = await api(`/api/businesses/${activeBusinessId}/conversations/${selectedConversation.id}/ai-draft`, { method: 'POST' }); setConversationReply(result.text); setNotice('AI draft loaded for review. It has not been sent.') }
    catch (cause) { setError(cause.message) } finally { setDraftReplyBusy(false) }
  }

  async function savePersonalAiPreferences(event) {
    event.preventDefault()
    try { setPersonalAiPreferences(await api('/api/personal-assistant/preferences', { method: 'PUT', body: personalAiPreferences })); setNotice('Your personal assistant preferences were saved.') }
    catch (cause) { setError(cause.message) }
  }

  async function generatePersonalDraft(event) {
    event.preventDefault(); if (!activeBusinessId) return
    setPersonalAiBusy(true); setError('')
    try { const result = await api(`/api/personal-assistant/drafts/business/${activeBusinessId}`, { method: 'POST', body: personalDraftRequest }); setPersonalDraft(result.text); setNotice(result.message) }
    catch (cause) { setError(cause.message) } finally { setPersonalAiBusy(false) }
  }

  async function addInventoryItem(path, body, onAdded) {
    setError(''); setLoading(true)
    try {
      const created = await api(`/api/businesses/${activeBusinessId}/inventory/${path}`, { method: 'POST', body })
      const refreshed = await api(`/api/businesses/${activeBusinessId}/inventory`)
      setInventory(refreshed); onAdded?.(created)
    } catch (cause) { setError(cause.message) } finally { setLoading(false) }
  }

  async function recordExpense(event) {
    event.preventDefault()
    setExpenseBusy(true); setError('')
    try {
      const created = await api(`/api/businesses/${activeBusinessId}/expenses`, { method: 'POST', body: { ...expenseForm, branchId: expenseForm.branchId || posBranchId, amount: Number(expenseForm.amount), reference: expenseForm.reference || null } })
      setNotice(`Expense recorded for ${created.branchName}.`)
      setExpenseForm((current) => ({ ...current, category: '', description: '', amount: '', reference: '', spentOn: new Date().toISOString().slice(0, 10) }))
      const to = new Date().toISOString().slice(0, 10); const fromDate = new Date(); fromDate.setDate(fromDate.getDate() - 29); const from = fromDate.toISOString().slice(0, 10)
      const branchQuery = activeBusiness?.role !== 'OWNER' && posBranchId ? `&branchId=${posBranchId}` : ''
      const [report, expenses, history] = await Promise.all([api(`/api/businesses/${activeBusinessId}/reports/summary?from=${from}&to=${to}${branchQuery}`), api(`/api/businesses/${activeBusinessId}/expenses?from=${from}&to=${to}${branchQuery}`), api(`/api/businesses/${activeBusinessId}/payments`)]); setBusinessReport(report); setBusinessExpenses(expenses); setPayments(history)
    } catch (cause) { setError(cause.message) } finally { setExpenseBusy(false) }
  }

  async function correctExpense(event) {
    event.preventDefault()
    if (!editingExpense) return
    try {
      await api(`/api/businesses/${activeBusinessId}/expenses/${editingExpense.id}`, { method: 'PUT', body: { ...expenseCorrectionForm, amount: Number(expenseCorrectionForm.amount) } })
      setNotice('Expense corrected and the change was added to its audit history.')
      setEditingExpense(null)
      const to = new Date().toISOString().slice(0, 10); const fromDate = new Date(); fromDate.setDate(fromDate.getDate() - 29)
      const from = fromDate.toISOString().slice(0, 10); const branchQuery = activeBusiness?.role !== 'OWNER' && posBranchId ? `&branchId=${posBranchId}` : ''
      const [report, expenses, history] = await Promise.all([api(`/api/businesses/${activeBusinessId}/reports/summary?from=${from}&to=${to}${branchQuery}`), api(`/api/businesses/${activeBusinessId}/expenses?from=${from}&to=${to}${branchQuery}`), api(`/api/businesses/${activeBusinessId}/payments`)]); setBusinessReport(report); setBusinessExpenses(expenses); setPayments(history)
    } catch (cause) { setError(cause.message) }
  }

  async function voidExpense(expense) {
    const reason = window.prompt(`Why are you voiding ${expense.category} (${settings?.currency} ${Number(expense.amount).toFixed(2)})?`)
    if (!reason?.trim()) return
    try {
      await api(`/api/businesses/${activeBusinessId}/expenses/${expense.id}/void`, { method: 'POST', body: { reason: reason.trim() } })
      setNotice('Expense voided. The reason and reversing ledger entry were recorded.')
      const to = new Date().toISOString().slice(0, 10); const fromDate = new Date(); fromDate.setDate(fromDate.getDate() - 29)
      const from = fromDate.toISOString().slice(0, 10); const branchQuery = activeBusiness?.role !== 'OWNER' && posBranchId ? `&branchId=${posBranchId}` : ''
      const [report, expenses, history] = await Promise.all([api(`/api/businesses/${activeBusinessId}/reports/summary?from=${from}&to=${to}${branchQuery}`), api(`/api/businesses/${activeBusinessId}/expenses?from=${from}&to=${to}${branchQuery}`), api(`/api/businesses/${activeBusinessId}/payments`)]); setBusinessReport(report); setBusinessExpenses(expenses); setPayments(history)
    } catch (cause) { setError(cause.message) }
  }

  async function saveBusinessNotificationSettings(event) {
    event.preventDefault()
    try { setBusinessNotificationSettings(await api(`/api/businesses/${activeBusinessId}/notification-settings`, { method: 'PUT', body: businessNotificationSettings })); setNotice('Notification preferences saved.') }
    catch (cause) { setError(cause.message) }
  }

  async function markNotificationRead(notificationId) {
    try { await api(`/api/businesses/${activeBusinessId}/notification-events/${notificationId}/read`, { method: 'POST' }); setInAppNotifications((items) => items.map((item) => item.id === notificationId ? { ...item, readAt: new Date().toISOString() } : item)) }
    catch (cause) { setError(cause.message) }
  }

  async function markAllNotificationsRead() {
    try { await api(`/api/businesses/${activeBusinessId}/notification-events/read-all`, { method: 'POST' }); setInAppNotifications((items) => items.map((item) => ({ ...item, readAt: item.readAt || new Date().toISOString() }))) }
    catch (cause) { setError(cause.message) }
  }

  async function createProduct(event) {
    event.preventDefault()
    await addInventoryItem('products', { ...productForm, categoryId: productForm.categoryId || null, brandId: productForm.brandId || null,
      batchTracked: productForm.batchTracked || ['PHARMACY', 'BEAUTY_COSMETICS'].includes(settings?.businessType),
      serialTracked: productForm.serialTracked || ['ELECTRONICS', 'HARDWARE'].includes(settings?.businessType),
      costPrice: Number(productForm.costPrice), sellingPrice: Number(productForm.sellingPrice), lowStockLevel: Number(productForm.lowStockLevel) }, (created) => {
      setProductForm({ categoryId: '', brandId: '', name: '', description: '', imageUrl: '', variantName: 'Standard', sku: '', barcode: '', costPrice: '0', sellingPrice: '0', lowStockLevel: '0', color: '', size: '', unitOfMeasure: 'each', batchTracked: false, serialTracked: false, warrantyMonths: 0, scaleBarcodePrefix: '', scalePlu: '', scaleBarcodeMode: 'WEIGHT' })
      setNotice(`${created.name} added to the catalog.`)
    })
  }

  async function uploadProductImage(event) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    setError('')
    setImageUploading(true)
    try {
      const uploaded = await uploadFile(`/api/businesses/${activeBusinessId}/media/images`, file)
      setProductForm((current) => ({ ...current, imageUrl: uploaded.imageUrl }))
      setNotice('Product image uploaded and ready to save with the product.')
    } catch (cause) { setError(cause.message) } finally { setImageUploading(false) }
  }

  async function recordStock(event) {
    event.preventDefault()
    await addInventoryItem('stock-movements', { ...stockForm, supplierId: stockForm.supplierId || null, quantity: Number(stockForm.quantity),
      batchNumber: stockForm.batchNumber || null, expiryDate: stockForm.expiryDate || null,
      serialNumbers: stockForm.serialNumbers.split(',').map((serial) => serial.trim()).filter(Boolean) }, (created) => {
      setStockForm((current) => ({ ...current, quantity: '', reason: '', batchNumber: '', expiryDate: '', serialNumbers: '' }))
      setNotice(`${created.movementType === 'RECEIVE' ? 'Stock received' : 'Stock adjusted'} for ${created.productName}.`)
    })
  }

  async function createInventoryRecall(product, variant) {
    const trackingType = variant.batchTracked ? 'BATCH' : variant.serialTracked ? 'SERIAL' : null
    if (!trackingType) return
    const rawCode = window.prompt(`${product.name} · ${variant.name}: enter ${trackingType === 'BATCH' ? 'the batch / lot number' : 'serial / IMEI number(s), comma separated'}`)
    if (!rawCode?.trim()) return
    const codes = rawCode.split(',').map((value) => value.trim()).filter(Boolean)
    const branchChoices = inventory.branches.map((branch, index) => `${index + 1}. ${branch.name}`).join('\n')
    const branchIndex = Number(window.prompt(`Choose the affected branch (or leave blank for all branches, owner only):\n${branchChoices}`) || 0) - 1
    const branchId = branchIndex >= 0 && branchIndex < inventory.branches.length ? inventory.branches[branchIndex].id : null
    if (activeBusiness?.role !== 'OWNER' && !branchId) { setError('Managers must choose an assigned branch for a recall.'); return }
    const reason = window.prompt('Recall reason:')
    if (!reason?.trim()) return
    try {
      for (const trackingCode of codes) await api(`/api/businesses/${activeBusinessId}/inventory/recalls`, { method: 'POST', body: { variantId: variant.id, trackingType, trackingCode, branchId, reason: reason.trim() } })
      const refreshed = await api(`/api/businesses/${activeBusinessId}/inventory/recalls`)
      setInventoryRecalls(refreshed)
      setNotice(`Recall recorded for ${codes.length} ${trackingType === 'BATCH' ? 'batch' : 'serial'} identifier(s). Affected receipts are listed in the recall report.`)
    } catch (cause) { setError(cause.message); api(`/api/businesses/${activeBusinessId}/inventory/recalls`).then(setInventoryRecalls).catch(() => {}) }
  }

  async function createVariant(event) {
    event.preventDefault()
    const productId = variantForm.productId
    await addInventoryItem(`products/${productId}/variants`, { ...variantForm,
      costPrice: Number(variantForm.costPrice), sellingPrice: Number(variantForm.sellingPrice), lowStockLevel: Number(variantForm.lowStockLevel), warrantyMonths: Number(variantForm.warrantyMonths) }, () => {
      setVariantForm({ productId: '', name: '', sku: '', barcode: '', costPrice: '0', sellingPrice: '0', lowStockLevel: '0', color: '', size: '', unitOfMeasure: 'each', batchTracked: false, serialTracked: false, warrantyMonths: 0, scaleBarcodePrefix: '', scalePlu: '', scaleBarcodeMode: 'WEIGHT' })
      setNotice('Product variant added.')
    })
  }

  function addToCart(product, variant, quantity = 1) {
    if (!posBranchId) { setError('Create a branch first, then select it for this sale.'); return }
    if(selectedTabId){setError('Finish settling this open tab before editing a separate POS cart.');return}
    const stock = variant.stock.find((item) => item.branchId === posBranchId)
    const available = Number(stock?.quantity || 0)
    if (available < quantity) { setError(`Only ${available} ${variant.unitOfMeasure} are available at this branch.`); return }
    setError('')
    const existing = cart.find((item) => item.variantId === variant.id)
    if (existing && existing.quantity + quantity > available) { setError(`Only ${available} ${variant.unitOfMeasure} are available at this branch.`); return }
    if (existing) setCart((current) => current.map((item) => item.variantId === variant.id ? { ...item, quantity: Math.round((item.quantity + quantity) * 1000) / 1000, available } : item))
    else setCart((current) => [...current, { variantId: variant.id, productName: product.name, variantName: variant.name, sku: variant.sku, unitPrice: Number(variant.sellingPrice), quantity, available, serialTracked: variant.serialTracked, unitOfMeasure: variant.unitOfMeasure, serialInput: '', kitchenNote: '' }])
  }

  function handlePosScan(event){
    if(event.key!=='Enter')return
    const code=posSearch.trim();if(!code)return
    const variants=inventory?.products.flatMap((product)=>product.variants.map((variant)=>({product,variant})))||[]
    const exact=variants.find(({variant})=>variant.barcode===code||variant.sku.toLowerCase()===code.toLowerCase())
    if(exact){event.preventDefault();addToCart(exact.product,exact.variant);setPosSearch('');return}
    if(!/^\d{13}$/.test(code))return
    event.preventDefault()
    const digits=[...code].map(Number);const check=(10-(digits.slice(0,12).reduce((sum,digit,index)=>sum+digit*(index%2===0?1:3),0)%10))%10
    if(check!==digits[12]){setError('The scanned scale barcode has an invalid check digit.');return}
    const prefix=code.slice(0,2),plu=code.slice(2,7),payload=Number(code.slice(7,12))
    const match=variants.find(({variant})=>variant.scaleBarcodePrefix===prefix&&variant.scalePlu===plu)
    if(!match){setError(`No scale item is configured for prefix ${prefix} and PLU ${plu}.`);return}
    if(!payload){setError('The scale barcode contains a zero weight or price.');return}
    if(match.variant.scaleBarcodeMode==='PRICE'){
      const embeddedPrice=payload/100,unitPrice=Number(match.variant.sellingPrice)
      const quantity=Math.round((embeddedPrice/unitPrice)*1000)/1000
      if(!Number.isFinite(quantity)||quantity<=0||Math.round(quantity*unitPrice*100)!==Math.round(embeddedPrice*100)){setError('This price-embedded label does not reconcile to the configured price per unit.');return}
      addToCart(match.product,match.variant,quantity);setPosSearch('');return
    }
    const quantity=gramsAsUnit(payload,match.variant.unitOfMeasure)
    if(quantity===null){setError('This scale barcode uses a unit without a configured mass conversion.');return}
    addToCart(match.product,match.variant,quantity);setPosSearch('')
  }

  async function connectSerialScale(){
    if(!navigator.serial){setError('This browser does not support Web Serial. Use a supported browser over HTTPS or localhost, or scan a configured weight label.');return}
    try{
      scaleStopRef.current=false
      const port=await navigator.serial.requestPort()
      await port.open({baudRate:Number(scaleBaudRate)})
      scalePortRef.current=port;setScaleConnected(true);setScaleReading('Waiting for scale data…')
      const decoder=new TextDecoderStream();const readableClosed=port.readable.pipeTo(decoder.writable).catch(()=>{});const reader=decoder.readable.getReader();scaleReaderRef.current=reader
      let buffer=''
      try{
        while(!scaleStopRef.current){
          const {value,done}=await reader.read();if(done)break
          buffer+=value
          const lines=buffer.split(/[\r\n]+/);buffer=lines.pop()||''
          for(const line of lines){
            const match=line.match(/([+-]?(?:\d+\.?\d*|\.\d+))\s*(kg|g|mg|lb|lbs|oz)?/i)
            if(!match)continue
            const reading=Number(match[1]);const unit=(match[2]||scaleOutputUnit).toLowerCase()
            const grams=unit==='kg'?reading*1000:unit==='g'?reading:unit==='mg'?reading/1000:unit==='lb'||unit==='lbs'?reading*453.59237:unit==='oz'?reading*28.349523125:null
            if(grams!==null&&Number.isFinite(grams)&&grams>=0)setScaleReading(String(grams))
          }
        }
      }finally{reader.releaseLock()}
      await readableClosed
    }catch(cause){if(!scaleStopRef.current)setError(cause.message||'Could not read the scale. Check its serial settings and output format.')}
    finally{try{await scalePortRef.current?.close()}catch{}scaleReaderRef.current=null;scalePortRef.current=null;setScaleConnected(false);setScaleReading('')}
  }

  async function disconnectSerialScale(){
    scaleStopRef.current=true
    try{await scaleReaderRef.current?.cancel()}catch{}
  }

  function addScaleReading(){
    const match=inventory?.products.flatMap((product)=>product.variants.map((variant)=>({product,variant}))).find((item)=>item.variant.id===scaleVariantId)
    if(!match){setError('Choose a scale-enabled product before adding a weight.');return}
    const quantity=gramsAsUnit(Number(scaleReading),match.variant.unitOfMeasure)
    if(!Number.isFinite(quantity)||quantity<=0){setError('The scale has not provided a valid positive weight.');return}
    addToCart(match.product,match.variant,quantity)
    setScaleReading('')
  }

  function setCartQuantity(variantId, value) {
    const quantity = Number(value)
    if (!Number.isFinite(quantity) || quantity <= 0) { setCart((current) => current.filter((item) => item.variantId !== variantId)); return }
    setCart((current) => current.map((item) => item.variantId === variantId ? { ...item, quantity: Math.min(quantity, item.available) } : item))
  }

  function setCartKitchenNote(variantId, value) {
    setCart((current) => current.map((item) => item.variantId === variantId ? { ...item, kitchenNote: value } : item))
  }

  async function addRestaurantTable(event) {
    event.preventDefault()
    try {
      const table = await api(`/api/businesses/${activeBusinessId}/restaurant/tables`, { method: 'POST', body: { branchId: posBranchId, name: restaurantTableName, seats: Number(restaurantTableSeats) } })
      setRestaurantTables((current) => [...current, table].sort((a, b) => a.name.localeCompare(b.name)))
      setSelectedTableId(table.id); setRestaurantTableName(''); setNotice(`${table.name} added.`)
    } catch (cause) { setError(cause.message) }
  }

  async function changeKitchenStatus(ticket, status) {
    try {
      if (ticket.tabId) { const updated = await api(`/api/businesses/${activeBusinessId}/restaurant/tab-kitchen/${ticket.id}`, { method: 'PUT', body: { branchId: posBranchId, status } }); setTabKitchenTickets((current) => status === 'SERVED' ? current.filter((item) => item.id !== ticket.id) : current.map((item) => item.id === ticket.id ? updated : item)) }
      else { const updated = await api(`/api/businesses/${activeBusinessId}/restaurant/kitchen/${ticket.id}`, { method: 'PUT', body: { branchId: posBranchId, status } }); setKitchenTickets((current) => status === 'SERVED' ? current.filter((item) => item.id !== ticket.id) : current.map((item) => item.id === ticket.id ? updated : item)) }
    } catch (cause) { setError(cause.message) }
  }

  async function sendToKitchen() {
    if (!selectedTableId || !cart.length) return
    setError('')
    try {
      await api(`/api/businesses/${activeBusinessId}/restaurant/tabs`, { method: 'POST', body: { branchId: posBranchId, tableId: selectedTableId, lines: cart.map((line) => ({ variantId: line.variantId, quantity: Number(line.quantity), kitchenNote: line.kitchenNote || '' })) } })
      setCart([]); setSelectedTabId('')
      const [tabs, tickets, tabTickets, nextInventory] = await Promise.all([api(`/api/businesses/${activeBusinessId}/restaurant/tabs?branchId=${posBranchId}`), api(`/api/businesses/${activeBusinessId}/restaurant/kitchen?branchId=${posBranchId}`), api(`/api/businesses/${activeBusinessId}/restaurant/tab-kitchen?branchId=${posBranchId}`), api(`/api/businesses/${activeBusinessId}/inventory`)])
      setRestaurantTabs(tabs); setKitchenTickets(tickets); setTabKitchenTickets(tabTickets); setInventory(nextInventory); setNotice('Items sent to the kitchen and stock reserved on the open table tab.')
    } catch (cause) { setError(cause.message) }
  }

  function loadRestaurantTab(tab) {
    const linesByVariant = new Map()
    for (const item of tab.items) {
      const found = inventory?.products.flatMap((product) => product.variants.map((variant) => ({ product, variant }))).find(({ variant }) => variant.id === item.variantId)
      const reserved = tab.items.filter((line) => line.variantId === item.variantId).reduce((sum, line) => sum + Number(line.quantity), 0)
      const stock = found?.variant.stock.find((entry) => entry.branchId === posBranchId)
      const current=linesByVariant.get(item.variantId)
      if(current){current.kitchenNote=[current.kitchenNote,item.kitchenNote].filter(Boolean).join('; ')}
      else linesByVariant.set(item.variantId,{ variantId: item.variantId, productName: found?.product.name || item.productName, variantName: found?.variant.name || '', sku: item.sku, unitPrice: Number(item.unitPrice), quantity: reserved, available: Number(stock?.quantity || 0) + reserved, serialTracked: false, unitOfMeasure: found?.variant.unitOfMeasure || 'each', serialInput: '', kitchenNote: item.kitchenNote || '' })
    }
    const lines=[...linesByVariant.values()]
    setSelectedTableId(tab.tableId); setSelectedTabId(tab.id); setCart(lines); setCashTendered(''); setLastSale(null)
  }

  async function cancelRestaurantTab(tab) {
    try { await api(`/api/businesses/${activeBusinessId}/restaurant/tabs/${tab.id}?branchId=${posBranchId}`, { method: 'DELETE' }); const [tabs,nextInventory]=await Promise.all([api(`/api/businesses/${activeBusinessId}/restaurant/tabs?branchId=${posBranchId}`),api(`/api/businesses/${activeBusinessId}/inventory`)]); setRestaurantTabs(tabs); setInventory(nextInventory); if(selectedTabId===tab.id){setSelectedTabId('');setCart([])}; setNotice(`Open tab for ${tab.tableName} cancelled and stock released.`) }
    catch (cause) { setError(cause.message) }
  }

  async function addCustomer(event) {
    event.preventDefault()
    try {
      const customer = await api(`/api/businesses/${activeBusinessId}/customers`, { method: 'POST', body: customerForm })
      setCustomers((current) => [...current, customer].sort((a, b) => a.name.localeCompare(b.name)))
      setCustomerOrderForm((current) => ({ ...current, customerId: current.customerId || customer.id }))
      setCustomerForm({ name: '', email: '', phone: '' }); setNotice('Customer saved.')
    } catch (cause) { setError(cause.message) }
  }

  async function addCustomerOrder(event) {
    event.preventDefault()
    try {
      const order = await api(`/api/businesses/${activeBusinessId}/orders`, { method: 'POST', body: { branchId: posBranchId, customerId: customerOrderForm.customerId, discountPercent: Number(customerOrderForm.discountPercent), shippingFee: Number(customerOrderForm.shippingFee), lines: customerOrderForm.lines.map((line) => ({ variantId: line.variantId, quantity: Number(line.quantity) })) } })
      setCustomerOrders((current) => [order, ...current]); setNotice(`Order ${order.orderNumber} saved.`)
    } catch (cause) { setError(cause.message) }
  }

  async function updateCustomerOrder(order, status) {
    try {
      const updated = await api(`/api/businesses/${activeBusinessId}/orders/${order.id}/status`, { method: 'PUT', body: { status } })
      setCustomerOrders((current) => current.map((item) => item.id === updated.id ? updated : item))
    } catch (cause) { setError(cause.message) }
  }

  async function recordOrderPayment(order) {
    const balance = Number(order.total) - Number(order.paidTotal || 0)
    const amount = window.prompt(`Payment amount (balance ${balance.toFixed(2)}):`, balance.toFixed(2))
    if (amount === null || !Number.isFinite(Number(amount)) || Number(amount) <= 0) return
    const method = window.prompt('Payment method: CASH, CARD, or DIGITAL', 'CASH')
    if (!method?.trim()) return
    try {
      const updated = await api(`/api/businesses/${activeBusinessId}/orders/${order.id}/payments`, { method: 'POST', body: { amount: Number(amount), method: method.trim().toUpperCase() } })
      setCustomerOrders((current) => current.map((item) => item.id === updated.id ? updated : item))
      api(`/api/businesses/${activeBusinessId}/payments`).then(setPayments).catch(() => {})
    } catch (cause) { setError(cause.message) }
  }

  async function returnCustomerOrder(order) {
    if(order.fulfilledSaleId){await openReceipt(order.fulfilledSaleId);return}
    const reason = window.prompt(`Reason for returning order ${order.orderNumber}?`)
    if (!reason?.trim()) return
    try {
      const result = await api(`/api/businesses/${activeBusinessId}/orders/${order.id}/returns`, { method: 'POST', body: { reason: reason.trim() } })
      setCustomerOrders((current) => current.map((item) => item.id === order.id ? { ...item, status: result.orderStatus } : item))
      setNotice(`Order return recorded. Cash refund: ${settings?.currency} ${Number(result.refundTotal).toFixed(2)}.`)
      api(`/api/businesses/${activeBusinessId}/inventory`).then(setInventory).catch(() => {})
      api(`/api/businesses/${activeBusinessId}/payments`).then(setPayments).catch(() => {})
    } catch (cause) { setError(cause.message) }
  }

  async function fulfillCustomerOrder(order){
    try{
      const lines=await api(`/api/businesses/${activeBusinessId}/orders/${order.id}/fulfillment-lines`)
      const serialLines=[]
      for(const line of lines.filter((item)=>item.serialTracked)){
        const raw=window.prompt(`${line.productName} · ${line.variantName}: enter ${line.quantity} serial / IMEI values separated by commas:`)
        if(raw===null)return
        const serialNumbers=raw.split(',').map((value)=>value.trim()).filter(Boolean)
        if(serialNumbers.length!==Number(line.quantity)){setError(`Enter one serial / IMEI for each unit of ${line.sku}.`);return}
        serialLines.push({variantId:line.variantId,serialNumbers})
      }
      const sale=await api(`/api/businesses/${activeBusinessId}/orders/${order.id}/fulfill-via-pos`,{method:'POST',body:{lines:serialLines}})
      setLastSale(sale);setCart([]);setSelectedTabId('');setNotice(`Order ${order.orderNumber} fulfilled through POS receipt ${sale.receiptNumber}. No second customer payment was collected.`)
      const [nextOrders,nextInventory,nextSales,nextPayments]=await Promise.all([api(`/api/businesses/${activeBusinessId}/orders`),api(`/api/businesses/${activeBusinessId}/inventory`),api(`/api/businesses/${activeBusinessId}/sales`),api(`/api/businesses/${activeBusinessId}/payments`)]);setCustomerOrders(nextOrders);setInventory(nextInventory);setRecentSales(nextSales);setPayments(nextPayments)
    }catch(cause){setError(cause.message)}
  }

  async function createWarrantyClaim(event) {
    event.preventDefault()
    try {
      const claim = await api(`/api/businesses/${activeBusinessId}/warranty-claims`, { method: 'POST', body: warrantyForm })
      setWarrantyClaims((current) => [claim, ...current]); setWarrantyForm({ serialNumber: '', issue: '' }); setNotice('Warranty claim opened.')
    } catch (cause) { setError(cause.message) }
  }

  async function updateWarrantyClaim(claim, status) {
    const resolution = ['RESOLVED', 'REPLACED'].includes(status) ? window.prompt('Record the repair or replacement outcome:') : null
    if (['RESOLVED', 'REPLACED'].includes(status) && !resolution?.trim()) return
    const replacementSerialNumber = status === 'REPLACED' ? window.prompt('Scan or enter the replacement unit serial / IMEI:') : null
    if (status === 'REPLACED' && !replacementSerialNumber?.trim()) return
    try {
      const updated = await api(`/api/businesses/${activeBusinessId}/warranty-claims/${claim.id}`, { method: 'PUT', body: { status, resolution, replacementSerialNumber } })
      setWarrantyClaims((current) => current.map((item) => item.id === updated.id ? updated : item))
    } catch (cause) { setError(cause.message) }
  }

  async function createPurchase(event) {
    event.preventDefault()
    try {
      const purchase = await api(`/api/businesses/${activeBusinessId}/purchase-orders`, { method: 'POST', body: {
        branchId: posBranchId, supplierId: purchaseForm.supplierId,
        lines: purchaseForm.lines.map((line) => ({ variantId: line.variantId, quantity: Number(line.quantity), unitCost: Number(line.unitCost) })),
      } })
      setPendingPurchase(purchase)
      setPurchaseReceiptLines(purchase.lines.map((line, index) => ({ purchaseOrderItemId: line.id, variantId: line.variantId,
        quantity: String(Number(line.quantity) - Number(line.receivedQuantity)), batchNumber: purchaseForm.lines[index]?.batchNumber || '',
        expiryDate: purchaseForm.lines[index]?.expiryDate || '', serialNumbers: purchaseForm.lines[index]?.serialNumbers || '' })))
      setNotice(`Purchase ${purchase.orderNumber} saved as a draft. Receive it to update stock.`)
      setPurchaseOrders((current) => [purchase, ...current])
    } catch (cause) { setError(cause.message) }
  }

  async function receivePendingPurchase() {
    if (!pendingPurchase) return
    try {
      const receiving = purchaseReceiptLines.filter((line) => Number(line.quantity) > 0)
      if (!receiving.length) { setError('Enter a quantity for at least one purchase line.'); return }
      const purchase = await api(`/api/businesses/${activeBusinessId}/purchase-orders/${pendingPurchase.id}/receipts`, { method: 'POST', body: { lines: receiving.map((line) => ({
        purchaseOrderItemId: line.purchaseOrderItemId, quantity: Number(line.quantity),
        batchNumber: line.batchNumber || null, expiryDate: line.expiryDate || null,
        serialNumbers: line.serialNumbers.split(',').map((serial) => serial.trim()).filter(Boolean),
      })) } })
      if (purchase.status === 'RECEIVED') {
        setPendingPurchase(null); setPurchaseForm({ supplierId: '', lines: [{ variantId: '', quantity: '1', unitCost: '0', batchNumber: '', expiryDate: '', serialNumbers: '' }] }); setPurchaseReceiptLines([])
      } else setPendingPurchase(purchase)
      setPurchaseOrders((current) => purchase.status === 'RECEIVED' ? current.filter((item) => item.id !== purchase.id) : current.map((item) => item.id === purchase.id ? purchase : item))
      if (purchase.status !== 'RECEIVED') setPurchaseReceiptLines((current) => purchase.lines.map((line) => {
        const existing = current.find((item) => item.purchaseOrderItemId === line.id)
        return { ...(existing || {}), purchaseOrderItemId: line.id, variantId: line.variantId, quantity: String(Number(line.quantity) - Number(line.receivedQuantity)) }
      }))
      setNotice(`Purchase ${purchase.orderNumber}: ${purchase.status.toLowerCase().replace('_', ' ')}.`)
      api(`/api/businesses/${activeBusinessId}/inventory`).then(setInventory).catch(() => {})
    } catch (cause) { setError(cause.message) }
  }

  function resumePurchase(order) {
    setPendingPurchase(order)
    setPurchaseReceiptLines(order.lines.map((line) => ({ purchaseOrderItemId: line.id, variantId: line.variantId, quantity: String(Number(line.quantity) - Number(line.receivedQuantity)), batchNumber: '', expiryDate: '', serialNumbers: '' })))
    setPurchaseForm({ supplierId: order.supplierId, lines: order.lines.map((line) => ({ variantId: line.variantId, quantity: String(line.quantity), unitCost: String(line.unitCost), batchNumber: '', expiryDate: '', serialNumbers: '' })) })
    setPosBranchId(order.branchId)
  }

  async function approvePurchase(order) {
    try {
      const approved = await api(`/api/businesses/${activeBusinessId}/purchase-orders/${order.id}/approve`, { method: 'PUT' })
      setPendingPurchase((current) => current?.id === order.id ? approved : current)
      setPurchaseOrders((current) => current.map((item) => item.id === order.id ? approved : item))
      setNotice(`Purchase ${approved.orderNumber} approved. You can now receive stock.`)
    } catch (cause) { setError(cause.message) }
  }

  async function recordSupplierPayment(order){
    const balance=Number(order.balanceDue||0);if(balance<=0)return
    const amount=window.prompt(`Payment amount for ${order.orderNumber} (received balance ${balance.toFixed(2)}):`,balance.toFixed(2))
    if(amount===null||!Number.isFinite(Number(amount))||Number(amount)<=0)return
    const method=window.prompt('Supplier payment method: CASH, BANK, MPESA, CARD, or DIGITAL','BANK')
    if(!method?.trim())return
    const paymentReference=window.prompt('Receipt, bank, or M-Pesa reference (optional):','')
    try{const updated=await api(`/api/businesses/${activeBusinessId}/purchase-orders/${order.id}/payments`,{method:'POST',body:{amount:Number(amount),method:method.trim().toUpperCase(),paymentReference:paymentReference?.trim()||null}});setPurchaseOrders((current)=>current.map((item)=>item.id===updated.id?updated:item));api(`/api/businesses/${activeBusinessId}/payments`).then(setPayments).catch(()=>{});setNotice(`Supplier payment recorded for ${order.orderNumber}. Remaining payable: ${Number(updated.balanceDue).toFixed(2)}.`)}catch(cause){setError(cause.message)}
  }

  async function applySupplierCredit(order){
    const sources=purchaseOrders.filter((candidate)=>candidate.id!==order.id&&candidate.supplierId===order.supplierId&&Number(candidate.supplierCredit||0)>0)
    if(!sources.length){setError('There is no unused credit from another purchase for this supplier.');return}
    const sourceChoices=sources.map((candidate,index)=>`${index+1}. ${candidate.orderNumber} (${settings?.currency} ${Number(candidate.supplierCredit).toFixed(2)} available)`).join('\n')
    const selected=Number(window.prompt(`Choose the purchase with available supplier credit:\n${sourceChoices}`))-1
    if(!Number.isInteger(selected)||selected<0||selected>=sources.length)return
    const source=sources[selected], maximum=Math.min(Number(source.supplierCredit),Number(order.balanceDue||0))
    if(maximum<=0){setError('This purchase has no payable balance for supplier credit.');return}
    const amount=Number(window.prompt(`Amount to apply to ${order.orderNumber} (up to ${maximum.toFixed(2)}):`,maximum.toFixed(2)))
    if(!Number.isFinite(amount)||amount<=0||amount>maximum){setError('Enter an amount within the available supplier credit and payable balance.');return}
    try{
      const updated=await api(`/api/businesses/${activeBusinessId}/purchase-orders/${order.id}/credit-applications`,{method:'POST',body:{sourcePurchaseOrderId:source.id,amount}})
      setPurchaseOrders((current)=>current.map((item)=>item.id===updated.id?updated:item))
      const refreshed=await api(`/api/businesses/${activeBusinessId}/purchase-orders`)
      setPurchaseOrders(refreshed)
      api(`/api/businesses/${activeBusinessId}/payments`).then(setPayments).catch(()=>{})
      setNotice(`Supplier credit applied from ${source.orderNumber}. Remaining payable: ${settings?.currency} ${Number(updated.balanceDue).toFixed(2)}.`)
    }catch(cause){setError(cause.message)}
  }

  async function returnSupplierGoods(order){
    const available=order.lines.filter((line)=>Number(line.receivedQuantity)>Number(line.returnedQuantity||0))
    if(!available.length){setError('All received units on this purchase have already been returned.');return}
    const choices=available.map((line,index)=>{const variant=inventory?.products.flatMap((product)=>product.variants).find((item)=>item.id===line.variantId);return `${index+1}. ${variant?.name||'Purchase line'} (${Number(line.receivedQuantity)-Number(line.returnedQuantity||0)} available)`}).join('\n')
    const selected=Number(window.prompt(`Choose a line to return:\n${choices}`))-1
    if(!Number.isInteger(selected)||selected<0||selected>=available.length)return
    const line=available[selected],variant=inventory?.products.flatMap((product)=>product.variants).find((item)=>item.id===line.variantId)
    const maximum=Number(line.receivedQuantity)-Number(line.returnedQuantity||0)
    const quantity=Number(window.prompt(`Quantity to return (up to ${maximum}):`))
    if(!Number.isFinite(quantity)||quantity<=0||quantity>maximum){setError('Enter a return quantity within the unreturned received amount.');return}
    const batchNumber=variant?.batchTracked?window.prompt('Batch number to return:'):null
    if(variant?.batchTracked&&!batchNumber?.trim())return
    const serialNumbers=variant?.serialTracked?window.prompt('Serial / IMEI numbers, comma separated:')?.split(',').map((value)=>value.trim()).filter(Boolean):[]
    if(variant?.serialTracked&&(!serialNumbers.length||serialNumbers.length!==quantity)){setError('Enter one serial / IMEI for each whole unit being returned.');return}
    const reason=window.prompt('Reason for supplier return:')
    if(!reason?.trim())return
    const creditReference=window.prompt('Supplier credit note reference (optional):')
    try{
      const updated=await api(`/api/businesses/${activeBusinessId}/purchase-orders/${order.id}/returns`,{method:'POST',body:{reason:reason.trim(),creditReference:creditReference?.trim()||null,lines:[{purchaseOrderItemId:line.id,quantity,batchNumber:batchNumber?.trim()||null,serialNumbers}]}})
      setPurchaseOrders((current)=>current.map((item)=>item.id===updated.id?updated:item));api(`/api/businesses/${activeBusinessId}/payments`).then(setPayments).catch(()=>{});api(`/api/businesses/${activeBusinessId}/inventory`).then(setInventory).catch(()=>{});setNotice(`Supplier return recorded. Credit: ${settings?.currency} ${Number(updated.returnedTotal).toFixed(2)}; supplier credit balance: ${settings?.currency} ${Number(updated.supplierCredit).toFixed(2)}.`)
    }catch(cause){setError(cause.message)}
  }

  async function refundLastSale() {
    if (!lastSale) return
    const reason = window.prompt('Reason for returning this sale?')
    if (!reason?.trim()) return
    try {
      const result = await api(`/api/businesses/${activeBusinessId}/sales/${lastSale.id}/returns`, { method: 'POST', body: { reason: reason.trim(), lines: lastSale.lines.map((line) => ({ saleItemId: line.id, quantity: line.quantity, serialNumbers: line.serialNumbers || [], batches: line.batches || [] })) } })
      setNotice(`Return recorded. Cash refund: ${settings?.currency} ${Number(result.refundTotal).toFixed(2)}.`)
      setLastSale(null)
      api(`/api/businesses/${activeBusinessId}/inventory`).then(setInventory).catch(() => {})
      api(`/api/businesses/${activeBusinessId}/payments`).then(setPayments).catch(() => {})
      api(`/api/businesses/${activeBusinessId}/sales`).then(setRecentSales).catch(() => {})
      api(`/api/businesses/${activeBusinessId}/orders`).then(setCustomerOrders).catch(() => {})
    } catch (cause) { setError(cause.message) }
  }

  async function openReceipt(saleId) {
    try { setLastSale(await api(`/api/businesses/${activeBusinessId}/sales/${saleId}`)) }
    catch (cause) { setError(cause.message) }
  }

  async function checkout(event) {
    event.preventDefault()
    if (!cart.length || !posBranchId) return
    setError(''); setLoading(true)
    try {
      const sale = await api(`/api/businesses/${activeBusinessId}/sales`, { method: 'POST', body: {
        branchId: posBranchId,
        tableId: settings?.businessType === 'RESTAURANT' ? selectedTableId || null : null,
        tabId: settings?.businessType === 'RESTAURANT' ? selectedTabId || null : null,
        discountPercent: Number(discountPercent || 0),
        paymentMethod: posPaymentMethod,
        paymentReference: posPaymentReference.trim() || null,
        amountTendered: posPaymentMethod === 'CASH' ? Number(cashTendered || 0) : Number(posTotals.total.toFixed(2)),
        lines: cart.map((line) => ({ variantId: line.variantId, quantity: line.quantity, serialNumbers: line.serialInput.split(',').map((serial) => serial.trim()).filter(Boolean) })),
      } })
      setLastSale(sale); setCart([]); setSelectedTabId(''); setDiscountPercent('0'); setCashTendered(''); setPosPaymentReference('')
      api(`/api/businesses/${activeBusinessId}/inventory`).then(setInventory).catch(() => {})
      if(selectedTabId){api(`/api/businesses/${activeBusinessId}/restaurant/tabs?branchId=${posBranchId}`).then(setRestaurantTabs).catch(()=>{})}
      api(`/api/businesses/${activeBusinessId}/sales`).then(setRecentSales).catch(() => {})
      setNotice(`Sale complete. Receipt ${sale.receiptNumber}.`)
    } catch (cause) { setError(cause.message) } finally { setLoading(false) }
  }

  function selectBusiness(id) {
    if (id !== activeBusinessId) {
      setProductForm({ categoryId: '', brandId: '', name: '', description: '', variantName: 'Standard', sku: '', barcode: '', costPrice: '0', sellingPrice: '0', lowStockLevel: '0', color: '', size: '', unitOfMeasure: 'each', batchTracked: false, serialTracked: false, warrantyMonths: 0, scaleBarcodePrefix: '', scalePlu: '', scaleBarcodeMode: 'WEIGHT' })
      setStockForm({ branchId: '', variantId: '', movementType: 'RECEIVE', quantity: '', reason: '', supplierId: '', batchNumber: '', expiryDate: '', serialNumbers: '' })
      setVariantForm({ productId: '', name: '', sku: '', barcode: '', costPrice: '0', sellingPrice: '0', lowStockLevel: '0', color: '', size: '', unitOfMeasure: 'each', batchTracked: false, serialTracked: false, warrantyMonths: 0, scaleBarcodePrefix: '', scalePlu: '', scaleBarcodeMode: 'WEIGHT' })
    }
    setActiveBusinessId(id)
    session.setActiveBusinessId(id)
    setError('')
    setNotice('')
  }

  function signOut() {
    session.clear()
    setToken(null)
    setUser(null)
    setBusinesses([])
    setActiveBusinessId(null)
    setError('')
    setNotice('')
  }

  if (!token) {
    return (
      <AuthScreen
        mode={authMode}
        setMode={(mode) => { setAuthMode(mode); setError('') }}
        form={authForm}
        setForm={setAuthForm}
        onSubmit={submitAuth}
        loading={loading}
        error={error}
      />
    )
  }

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand-lockup">
          <div className="brand-mark"><Command size={19} strokeWidth={2.5} /></div>
          <div><strong>DY Commerce</strong><span>Business workspace</span></div>
        </div>

        <div className="side-section-label">YOUR BUSINESSES</div>
        <div className="business-list">
          {businesses.map((business) => (
            <button
              className={`business-item ${business.id === activeBusinessId ? 'selected' : ''}`}
              key={business.id}
              onClick={() => selectBusiness(business.id)}
            >
              <span className="business-icon"><Building2 size={16} /></span>
              <span className="business-name">{business.name}</span>
              {business.id === activeBusinessId && <Check size={15} className="selected-check" />}
            </button>
          ))}
        </div>
        <button className="add-business-button" onClick={() => setShowCreate(true)}>
          <Plus size={16} /> Add a business
        </button>

        <div className="sidebar-bottom">
          <div className="secure-note"><ShieldCheck size={16} /><span>Your workspace is private<br />to your account.</span></div>
          <button className="profile-button" onClick={signOut}>
            <span className="avatar">{user?.fullName?.slice(0, 1)?.toUpperCase() || <UserRound size={16} />}</span>
            <span className="profile-copy"><strong>{user?.fullName || 'Your account'}</strong><small>{user?.email || ''}</small></span>
            <LogOut size={16} className="logout-icon" />
          </button>
        </div>
      </aside>

      <main className="main-panel">
        <header className="topbar">
          <div className="breadcrumbs"><span>Workspace</span><span className="crumb-divider">/</span><strong>{activeBusiness?.name || 'Choose a business'}</strong></div>
          <div className="topbar-actions">
            <span className="secure-pill"><span className="secure-dot" /> Private workspace</span>
            <button className="help-button" title="Help"><CircleHelp size={18} /></button>
          </div>
        </header>

        <section className="content-area">
          {error && <div className="alert error-alert">{error}</div>}
          {notice && <div className="alert success-alert">{notice}</div>}

          {loading && businesses.length === 0 ? (
            <div className="loading-card">Loading your businesses…</div>
          ) : businesses.length === 0 ? (
            <WelcomeEmpty onCreate={() => setShowCreate(true)} />
          ) : (
            <>
              <div className="page-intro">
                <div>
                  <div className="eyebrow"><span className="eyebrow-line" /> DY COMMERCE · WORKSPACE OVERVIEW</div>
                  <h1>Your businesses,<br /><span>all in one place.</span></h1>
                  <p>Switch between workspaces without signing out. Each business stays separate.</p>
                </div>
                <button className="primary-button intro-create" onClick={() => setShowCreate(true)}><Plus size={17} /> New business</button>
              </div>

              {platformOverview && <section className="platform-overview"><span className="card-label">PLATFORM ADMINISTRATION</span><h3>Service overview</h3><PlatformAnalyticsTrends/><div><span>{platformOverview.users} users</span><span>{platformOverview.businesses} businesses</span><span>{platformOverview.memberships} memberships</span></div>{platformAnalytics && <p>{platformAnalytics.completedSales} completed sales ? {platformAnalytics.completedSalesTotal} gross sales ? {platformAnalytics.aiTokens} AI tokens ? {platformAnalytics.activeSubscriptions} active subscriptions ? {platformAnalytics.connectedMessagingChannels} messaging connections</p>}{platformHealth && <p><strong>API {platformHealth.apiStatus}</strong> ? Database {platformHealth.databaseStatus} ? Flyway {platformHealth.appliedMigrations} migrations {platformHealth.latestMigration ? `(latest ${platformHealth.latestMigration})` : ''}</p>}<h4>Recent businesses</h4>{platformOverview.recentBusinesses.map((item)=><p className="report-row" key={item.id}><span>{item.name}<small>{item.members} members ? {item.status || 'ACTIVE'}</small></span>{item.status !== 'ACTIVE' ? <button className="small-action" onClick={()=>setPlatformBusinessStatus(item,'ACTIVE')}>Restore</button> : <button className="small-action" onClick={()=>setPlatformBusinessStatus(item,'SUSPENDED')}>Suspend</button>}{item.status === 'ACTIVE' && <button className="text-button" onClick={()=>setPlatformBusinessStatus(item,'ARCHIVED')}>Archive</button>}</p>)}<h4>Accounts</h4>{platformUsers.slice(0,25).map((item)=><p className="report-row" key={item.id}><span>{item.fullName}<small>{item.email} ? {item.status}</small></span>{item.status === 'SUSPENDED' ? <button className="small-action" onClick={()=>setPlatformUserStatus(item,'ACTIVE')}>Restore</button> : <button className="small-action" onClick={()=>setPlatformUserStatus(item,'SUSPENDED')}>Suspend</button>}</p>)}<PlatformTemplateManager/><PlatformBillingManager businesses={platformOverview.recentBusinesses}/><small>Access is enabled for accounts in the server's PLATFORM_ADMIN_EMAILS list. Overview, management actions and health checks are audited.</small></section>}

              <div className="active-business-card">
                <div className="active-icon"><Store size={23} /></div>
                <div className="active-copy">
                  <span className="card-label">CURRENT BUSINESS</span>
                  <h2>{activeBusiness?.name || 'Select a business'}</h2>
                  <span className="owner-chip"><ShieldCheck size={13} /> {activeBusiness?.role || 'Member'}</span>
                </div>
                <div className="switch-control">
                  <label htmlFor="business-switch">Switch business</label>
                  <div className="select-wrap">
                    <select id="business-switch" value={activeBusinessId || ''} onChange={(event) => selectBusiness(event.target.value)}>
                      {businesses.map((business) => <option key={business.id} value={business.id}>{business.name}</option>)}
                    </select>
                    <ChevronDown size={15} />
                  </div>
                </div>
              </div>

              <div className="section-heading"><div><h3>Your workspaces</h3><p>{businesses.length} {businesses.length === 1 ? 'business' : 'businesses'} connected to your account</p></div><button className="text-button" onClick={() => setShowCreate(true)}>Create another <ArrowRight size={15} /></button></div>
              <div className="workspace-grid">
                {businesses.map((business, index) => (
                  <button className={`workspace-card ${business.id === activeBusinessId ? 'active' : ''}`} key={business.id} onClick={() => selectBusiness(business.id)}>
                    <div className={`workspace-card-icon tone-${index % 3}`}><Building2 size={19} /></div>
                    <span className="workspace-card-name">{business.name}</span>
                    <span className="workspace-card-role">{business.role.toLowerCase()}</span>
                    <span className="workspace-card-arrow"><ArrowDownUp size={15} /></span>
                  </button>
                ))}
                <button className="workspace-card add-card" onClick={() => setShowCreate(true)}>
                  <span className="add-card-icon"><Plus size={20} /></span><span className="workspace-card-name">Add business</span><span className="workspace-card-role">Create a new workspace</span>
                </button>
              </div>

              <div className="step-two-grid">
                <section className="management-panel">
                  <div className="management-heading"><div><span className="card-label">BUSINESS LOCATIONS</span><h3>Branches</h3><p>Organize this business into locations.</p></div><span className="count-badge">{branches.length}</span></div>
                  {branches.length ? <div className="branch-list">{branches.map((branch) => <div className="branch-row" key={branch.id}><span className="branch-pin"><Building2 size={15} /></span><span>{branch.name}</span></div>)}</div> : <p className="empty-inline">No branches yet. Create one when the business has more than one location.</p>}
                  {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <form className="inline-form" onSubmit={createBranch}><input aria-label="Branch name" placeholder="Branch name" maxLength="120" value={branchName} onChange={(event) => setBranchName(event.target.value)} required /><button className="small-action" disabled={loading}>Add branch</button></form>}
                </section>
                <section className="management-panel team-panel">
                  <div className="management-heading"><div><span className="card-label">PEOPLE WITH ACCESS</span><h3>Team access</h3><p>Roles determine what each person can manage.</p></div><span className="count-badge">{members.length}</span></div>
                  {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) ? <>
                    <div className="team-list">{members.map((member) => <div className="team-row" key={member.id}><span className="team-avatar">{member.fullName.slice(0, 1).toUpperCase()}</span><span className="team-person"><strong>{member.fullName}</strong><small>{member.email}</small></span><span className={`role-badge role-${member.role.toLowerCase()}`}>{member.role}</span>{activeBusiness?.role === 'OWNER' && member.role !== 'OWNER' && <><MemberPermissionEditor businessId={activeBusinessId} memberId={member.id} /><button type="button" className="text-button" onClick={()=>removeStaffMember(member)}>Remove</button></>}</div>)}</div>
                    <form className="staff-form" onSubmit={addStaff}>
                      <label>Account email<input type="email" placeholder="person@example.com" value={staffForm.email} onChange={(event) => setStaffForm({ ...staffForm, email: event.target.value })} required /></label>
                      <label>Role<select value={staffForm.role} onChange={(event) => setStaffForm({ ...staffForm, role: event.target.value })}>{activeBusiness?.role === 'OWNER' && <><option value="ADMINISTRATOR">Administrator</option><option value="MANAGER">Manager</option></>}{['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role) && <><option value="SALESPERSON">Salesperson</option><option value="CASHIER">Cashier</option></>}</select></label>
                      <fieldset><legend>Branch access</legend>{branches.length ? branches.map((branch) => <label className="branch-check" key={branch.id}><input type="checkbox" checked={staffForm.branchIds.includes(branch.id)} onChange={(event) => setStaffForm({ ...staffForm, branchIds: event.target.checked ? [...staffForm.branchIds, branch.id] : staffForm.branchIds.filter((id) => id !== branch.id) })} />{branch.name}</label>) : <span className="empty-inline">Create a branch before adding staff.</span>}</fieldset>
                      <button className="small-action" disabled={loading || !branches.length || !staffForm.branchIds.length}>Add staff member</button>
                      <small className="form-hint">They need an account first. Add their registered email, role, and permitted branches.</small>
                    </form>
                  </> : <p className="empty-inline">You can work in this business, but only an owner or manager can view or change the team.</p>}
                </section>
              </div>
              {activeBusiness?.role === 'OWNER' && settings && <form className="profile-settings-panel" onSubmit={saveSettings}>
                <div className="profile-settings-heading"><div><span className="card-label">BUSINESS CONFIGURATION</span><h3>Profile & settings</h3><p>These settings apply only to {activeBusiness.name}.</p>{storefrontEnabled && <a href={`/store/${activeBusinessId}`} target="_blank" rel="noreferrer">Open public store</a>}</div><div className="settings-heading-actions"><a className="small-action" href={`/website/${activeBusinessId}/edit`} target="_blank" rel="noreferrer">Build website</a><button type="button" className="small-action" onClick={toggleStorefront}>{storefrontEnabled ? 'Disable online store' : 'Publish online store'}</button><button className="primary-button" disabled={loading}>Save settings</button></div></div>
                <div className="settings-fields">
                  <label>Business name<input required maxLength="150" value={settings.name} onChange={(event) => setSettings({ ...settings, name: event.target.value })} /></label>
                  <label>Business type<select value={settings.businessType} onChange={(event) => setSettings({ ...settings, businessType: event.target.value })}><option value="GENERAL_RETAIL">General retail</option><option value="RESTAURANT">Restaurant</option><option value="PHARMACY">Pharmacy</option><option value="FASHION">Fashion</option><option value="SUPERMARKET">Supermarket</option><option value="ELECTRONICS">Electronics</option><option value="HARDWARE">Hardware</option><option value="BEAUTY_COSMETICS">Beauty & cosmetics</option><option value="OTHER">Other</option></select></label>
                  <label>Logo image URL<input type="url" maxLength="500" placeholder="https://..." value={settings.logoUrl || ''} onChange={(event) => setSettings({ ...settings, logoUrl: event.target.value })} /></label>
                  <label>Currency code<input required minLength="3" maxLength="3" placeholder="KES" value={settings.currency} onChange={(event) => setSettings({ ...settings, currency: event.target.value.toUpperCase() })} /></label>
                  <label>Time zone<input required maxLength="64" placeholder="Africa/Nairobi" value={settings.timeZone} onChange={(event) => setSettings({ ...settings, timeZone: event.target.value })} /></label>
                  <label>Contact email<input type="email" maxLength="254" value={settings.contactEmail} onChange={(event) => setSettings({ ...settings, contactEmail: event.target.value })} /></label>
                  <label>Phone<input maxLength="40" value={settings.contactPhone} onChange={(event) => setSettings({ ...settings, contactPhone: event.target.value })} /></label>
                  <label>Website<input type="url" maxLength="255" value={settings.website} onChange={(event) => setSettings({ ...settings, website: event.target.value })} /></label>
                  <label className="settings-wide">Address<textarea rows="2" maxLength="300" value={settings.address} onChange={(event) => setSettings({ ...settings, address: event.target.value })} /></label>
                  <label>Tax label<input maxLength="80" value={settings.taxName} onChange={(event) => setSettings({ ...settings, taxName: event.target.value })} /></label>
                  <label>Tax rate (%)<input type="number" min="0" max="100" step="0.01" value={settings.taxRate} onChange={(event) => setSettings({ ...settings, taxRate: event.target.value })} /></label>
                  <label className="settings-wide">Receipt footer<input maxLength="250" placeholder="Thank you for shopping with us" value={settings.receiptFooter} onChange={(event) => setSettings({ ...settings, receiptFooter: event.target.value })} /></label>
                </div>
                <div className="settings-options"><label><input type="checkbox" checked={settings.receiptShowLogo} onChange={(event) => setSettings({ ...settings, receiptShowLogo: event.target.checked })} /> Show logo on receipts</label><label><input type="checkbox" checked={settings.acceptCash} onChange={(event) => setSettings({ ...settings, acceptCash: event.target.checked })} /> Cash payments</label><label><input type="checkbox" checked={settings.acceptCard} onChange={(event) => setSettings({ ...settings, acceptCard: event.target.checked })} /> Card payments</label><label><input type="checkbox" checked={settings.acceptDigital} onChange={(event) => setSettings({ ...settings, acceptDigital: event.target.checked })} /> Digital payments</label></div>
              </form>}
              {activeBusiness?.role === 'OWNER' && <button type="button" className="text-button" onClick={archiveCurrentBusiness}>Archive this business</button>}
              {activeBusiness?.role === 'OWNER' && <form className="profile-settings-panel" onSubmit={saveStoreDelivery}>
                <div className="profile-settings-heading"><div><span className="card-label">ONLINE STORE FULFILLMENT</span><h3>Pickup and delivery</h3><p>Set the choices and fixed delivery fee shown at online checkout.</p></div><button className="primary-button">Save delivery options</button></div>
                <div className="settings-options"><label><input type="checkbox" checked={storeDelivery.pickupEnabled} onChange={(event) => setStoreDelivery({ ...storeDelivery, pickupEnabled: event.target.checked })} /> Customer pickup</label><label><input type="checkbox" checked={storeDelivery.deliveryEnabled} onChange={(event) => setStoreDelivery({ ...storeDelivery, deliveryEnabled: event.target.checked })} /> Local delivery</label></div>
                <div className="settings-fields"><label>Delivery fee<input type="number" min="0" step="0.01" value={storeDelivery.deliveryFee} onChange={(event) => setStoreDelivery({ ...storeDelivery, deliveryFee: event.target.value })} /></label><label>Delivery instructions<input maxLength="500" placeholder="Areas served or expected delivery window" value={storeDelivery.instructions || ''} onChange={(event) => setStoreDelivery({ ...storeDelivery, instructions: event.target.value })} /></label></div>
              </form>}
              {activeBusiness?.role === 'OWNER' && <form className="profile-settings-panel mpesa-settings" onSubmit={saveMpesaSettings}>
                <div className="profile-settings-heading"><div><span className="card-label">ONLINE PAYMENTS ? KENYA</span><h3>M-Pesa Daraja</h3><p>{mpesaSettings?.configured ? `Configured for shortcode ${mpesaSettings.shortcode} (${mpesaSettings.environment.toLowerCase()}).` : 'Connect this business?s own Daraja shortcode to accept checkout payments.'} Credentials are encrypted before storage.</p></div><button className="primary-button">Save M-Pesa settings</button></div>
                <div className="settings-fields"><label>Environment<select value={mpesaForm.environment} onChange={(event) => setMpesaForm({ ...mpesaForm, environment: event.target.value })}><option value="SANDBOX">Sandbox</option><option value="PRODUCTION">Production</option></select></label><label>Business shortcode<input required maxLength="16" value={mpesaForm.shortcode} onChange={(event) => setMpesaForm({ ...mpesaForm, shortcode: event.target.value })} /></label><label>Consumer key<input required autoComplete="off" value={mpesaForm.consumerKey} onChange={(event) => setMpesaForm({ ...mpesaForm, consumerKey: event.target.value })} /></label><label>Consumer secret<input required type="password" autoComplete="new-password" value={mpesaForm.consumerSecret} onChange={(event) => setMpesaForm({ ...mpesaForm, consumerSecret: event.target.value })} /></label><label>Passkey<input required type="password" autoComplete="new-password" value={mpesaForm.passkey} onChange={(event) => setMpesaForm({ ...mpesaForm, passkey: event.target.value })} /></label><label>Reversal initiator name <span>(optional)</span><input maxLength="100" value={mpesaForm.initiatorName} onChange={(event) => setMpesaForm({ ...mpesaForm, initiatorName: event.target.value })} /></label><label>Daraja SecurityCredential, encrypted by Safaricom <span>(optional)</span><input type="password" autoComplete="new-password" maxLength="1000" value={mpesaForm.securityCredential} onChange={(event) => setMpesaForm({ ...mpesaForm, securityCredential: event.target.value })} /></label></div><small>Refunds cancel an eligible unfulfilled storefront order. The order and its reserved stock stay unchanged until Daraja confirms the full reversal.</small>
              </form>}
              {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <section className="restaurant-panel operations-panel"><div className="profile-settings-heading"><div><span className="card-label">PAYMENT RECOVERY</span><h3>Pending M-Pesa checkouts</h3><p>Query Daraja when a customer payment callback has not arrived. Successful queries update the existing order payment once.</p></div></div>{mpesaPendingPayments.length?<div className="kitchen-queue">{mpesaPendingPayments.map((payment)=><article className="kitchen-ticket" key={payment.id}><div><strong>{payment.orderNumber}</strong><p>{settings?.currency} {Number(payment.amount).toFixed(2)} · Checkout {payment.checkoutRequestId}</p><small>Started {new Date(payment.createdAt).toLocaleString()} · {payment.reconciliationCount} checks{payment.lastCheckedAt?` · Last checked ${new Date(payment.lastCheckedAt).toLocaleString()}`:''}</small></div><button className="small-action" onClick={()=>reconcileMpesaPayment(payment)}>Check with Daraja</button></article>)}</div>:<p className="empty-inline">No pending M-Pesa checkouts need reconciliation.</p>}</section>}
              {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <section className="restaurant-panel operations-panel"><div className="profile-settings-heading"><div><span className="card-label">M-PESA REFUNDS</span><h3>Eligible payments</h3><p>Requests a full reversal to cancel an eligible single-payment storefront order. Its stock reservation is released only after Safaricom confirms success.</p></div></div>{mpesaRefundCandidates.length?<div className="kitchen-queue">{mpesaRefundCandidates.map((payment)=><article className="kitchen-ticket" key={payment.id}><div><strong>{payment.orderNumber}</strong><p>{settings?.currency} {Number(payment.amount).toFixed(2)} · Receipt {payment.receipt}</p><small>Paid {new Date(payment.createdAt).toLocaleString()}</small></div><button className="small-action" disabled={activeBusiness?.role === 'OWNER' && !mpesaSettings?.refundsEnabled} onClick={()=>refundMpesaPayment(payment)}>{activeBusiness?.role === 'OWNER' && !mpesaSettings?.refundsEnabled?'Configure reversal credentials':'Request reversal'}</button></article>)}</div>:<p className="empty-inline">No M-Pesa payments are eligible for reversal.</p>}{mpesaReversals.length>0&&<><h4>Recent reversal requests</h4><div className="kitchen-queue">{mpesaReversals.map((item)=><article className="kitchen-ticket" key={item.id}><div><strong>{item.orderNumber} · {item.status}</strong><p>{settings?.currency} {Number(item.amount).toFixed(2)} · Original receipt {item.originalReceipt}</p><small>{item.message || 'Waiting for Daraja result callback.'}</small></div></article>)}</div></>}</section>}
              {businessPlan && <section className="pos-panel subscription-panel"><span className="card-label">PLAN AND BILLING</span><h3>{businessPlan.name} ? {businessPlan.status}</h3><p>{businessPlan.currency} {Number(businessPlan.monthlyPrice).toFixed(2)} monthly ? renews {new Date(businessPlan.periodEnd).toLocaleDateString()}</p>{activeBusiness?.role === 'OWNER' && <button type="button" className="small-action" onClick={()=>cancelSubscription(!businessPlan.cancelAtPeriodEnd)}>{businessPlan.cancelAtPeriodEnd?'Resume subscription':'Cancel at period end'}</button>}<div className="kitchen-queue">{subscriptionInvoices.map((invoice)=><article className="kitchen-ticket" key={invoice.id}><div><strong>{invoice.invoiceNumber} ? {invoice.currency} {Number(invoice.amount).toFixed(2)}</strong><p>{invoice.status} ? due {new Date(invoice.dueAt).toLocaleDateString()}</p>{invoice.paymentReference&&<small>{invoice.paymentMethod}: {invoice.paymentReference}</small>}{invoice.status === 'DUE' && activeBusiness?.role === 'OWNER' && <button type="button" className="small-action" disabled={subscriptionPaymentBusy===invoice.id || !subscriptionContact.firstName || !subscriptionContact.lastName || !subscriptionContact.email || !subscriptionContact.phone} onClick={()=>startSubscriptionPayment(invoice.id)}>{subscriptionPaymentBusy===invoice.id?'Opening payment…':'Pay / enable recurring card payment'}</button>}</div></article>)}</div>{subscriptionInvoices.some((invoice)=>invoice.status==='DUE') && activeBusiness?.role === 'OWNER' && <div className="settings-fields"><label>Billing first name<input maxLength={80} value={subscriptionContact.firstName} onChange={(event)=>setSubscriptionContact({...subscriptionContact,firstName:event.target.value})}/></label><label>Last name<input maxLength={80} value={subscriptionContact.lastName} onChange={(event)=>setSubscriptionContact({...subscriptionContact,lastName:event.target.value})}/></label><label>Email<input type="email" maxLength={254} value={subscriptionContact.email} onChange={(event)=>setSubscriptionContact({...subscriptionContact,email:event.target.value})}/></label><label>Phone<input type="tel" maxLength={32} value={subscriptionContact.phone} onChange={(event)=>setSubscriptionContact({...subscriptionContact,phone:event.target.value})}/></label></div>}<small>PesaPal will confirm each payment by server status lookup. The hosted checkout can offer monthly card auto-pay; the payer must opt in there. Credentials and the registered HTTPS IPN are configured separately.</small></section>}
              <section className="pos-panel business-reports">
                {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <section className="restaurant-panel operations-panel"><div className="profile-settings-heading"><div><span className="card-label">BUSINESS NOTIFICATIONS</span><h3>Recent activity</h3><p>Payment, expense, and staff events for your business access.</p></div><button type="button" className="small-action" onClick={markAllNotificationsRead} disabled={!inAppNotifications.some((item) => !item.readAt)}>Mark all read</button></div>{activeBusiness?.role === 'OWNER' && <form className="settings-fields" onSubmit={saveBusinessNotificationSettings}>{[['paymentAlerts','Payment alerts'],['expenseAlerts','Expense alerts'],['staffActivityAlerts','Staff activity alerts']].map(([key,label])=><label className="checkbox-field" key={key}><input type="checkbox" checked={businessNotificationSettings[key]} onChange={(event)=>setBusinessNotificationSettings((current)=>({...current,[key]:event.target.checked}))}/>{label}</label>)}<button className="small-action">Save preferences</button></form>}{inAppNotifications.length ? <div className="kitchen-queue">{inAppNotifications.slice(0,12).map((item)=><article className="kitchen-ticket" key={item.id}><div><strong>{item.title}{!item.readAt&&<small> · New</small>}</strong><p>{item.body}</p><small>{item.branchName} · {new Date(item.createdAt).toLocaleString()}</small></div>{!item.readAt&&<button type="button" className="small-action" onClick={()=>markNotificationRead(item.id)}>Mark read</button>}</article>)}</div> : <p className="empty-inline">No business notifications yet.</p>}</section>}
                <div className="profile-settings-heading"><div><span className="card-label">BUSINESS INSIGHTS</span><h3>Last 30 days</h3><p>Sales totals and low stock for {activeBusiness?.role === 'OWNER' ? 'this business' : 'your selected branch'}.</p></div></div>
                {businessReport && <div className="report-metrics"><div><small>Sales</small><strong>{businessReport.saleCount}</strong></div><div><small>Gross</small><strong>{settings?.currency} {Number(businessReport.grossSales).toFixed(2)}</strong></div><div><small>Refunds</small><strong>{settings?.currency} {Number(businessReport.refunds).toFixed(2)}</strong></div><div><small>Net sales</small><strong>{settings?.currency} {Number(businessReport.netSales).toFixed(2)}</strong></div>{businessReport.expenses != null && <><div><small>Expenses</small><strong>{settings?.currency} {Number(businessReport.expenses).toFixed(2)}</strong></div><div><small>After expenses</small><strong>{settings?.currency} {Number(businessReport.netAfterExpenses).toFixed(2)}</strong></div></>}</div>}
                <div className="report-columns"><div><h4>Top items</h4>{businessReport?.topProducts?.length ? businessReport.topProducts.slice(0,5).map((item) => <p className="report-row" key={item.sku}><span>{item.name}<small>{item.sku} ? {item.quantity} sold</small></span><b>{settings?.currency} {Number(item.total).toFixed(2)}</b></p>) : <p className="empty-inline">No sales in this period.</p>}</div><div><h4>Low stock</h4>{businessNotices.length ? businessNotices.slice(0,6).map((notice) => <p className="report-row" key={notice.referenceId}><span>{notice.title}<small>{notice.detail}</small></span><b>Low</b></p>) : <p className="empty-inline">No low stock alerts.</p>}</div></div>
              </section>
              {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <section className="pos-panel business-expenses"><div className="profile-settings-heading"><div><span className="card-label">EXPENSES</span><h3>Business expenses</h3><p>Record costs by branch and payment method. Expenses appear in payment history and the 30-day report.</p></div></div><form className="settings-fields" onSubmit={recordExpense}>{activeBusiness?.role === 'OWNER' ? <label>Branch<select value={expenseForm.branchId || posBranchId} onChange={(event) => setExpenseForm({ ...expenseForm, branchId: event.target.value })} required><option value="">Choose branch</option>{branches.map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select></label> : <label>Branch<input value={branches.find((branch) => branch.id === posBranchId)?.name || 'Select a branch above'} readOnly required /></label>}<label>Category<input maxLength="80" placeholder="Rent, utilities, transport" value={expenseForm.category} onChange={(event) => setExpenseForm({ ...expenseForm, category: event.target.value })} required /></label><label>Description<input maxLength="250" value={expenseForm.description} onChange={(event) => setExpenseForm({ ...expenseForm, description: event.target.value })} required /></label><label>Amount ({settings?.currency})<input type="number" min="0.01" step="0.01" value={expenseForm.amount} onChange={(event) => setExpenseForm({ ...expenseForm, amount: event.target.value })} required /></label><label>Paid by<select value={expenseForm.paymentMethod} onChange={(event) => setExpenseForm({ ...expenseForm, paymentMethod: event.target.value })}><option value="CASH">Cash</option><option value="MPESA">M-Pesa</option><option value="BANK">Bank</option><option value="CARD">Card</option><option value="OTHER">Other</option></select></label><label>Date<input type="date" max={new Date().toISOString().slice(0,10)} value={expenseForm.spentOn} onChange={(event) => setExpenseForm({ ...expenseForm, spentOn: event.target.value })} required /></label><label>Reference (optional)<input maxLength="120" value={expenseForm.reference} onChange={(event) => setExpenseForm({ ...expenseForm, reference: event.target.value })} /></label><button className="small-action" disabled={expenseBusy || !(expenseForm.branchId || posBranchId)}>{expenseBusy ? 'Saving expense…' : 'Record expense'}</button></form>{businessExpenses.length ? <div className="kitchen-queue">{businessExpenses.slice(0,12).map((expense)=><article className="kitchen-ticket" key={expense.id}><div><strong>{expense.category} · {settings?.currency} {Number(expense.amount).toFixed(2)}</strong><p>{expense.description} · {expense.branchName}</p><small>{expense.spentOn} · {expense.paymentMethod}{expense.reference?` · ${expense.reference}`:''}</small></div></article>)}</div> : <p className="empty-inline">No expenses recorded in the last 30 days.</p>}</section>}
              {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <section className="restaurant-panel operations-panel"><div className="profile-settings-heading"><div><span className="card-label">EXPENSE AUDIT</span><h3>Correct or void an expense</h3><p>Corrections retain before/after values. Voids add a reason and a reversing payment-ledger entry.</p></div></div>{editingExpense && <form className="settings-fields" onSubmit={correctExpense}><label>Category<input maxLength="80" value={expenseCorrectionForm.category} onChange={(event)=>setExpenseCorrectionForm({...expenseCorrectionForm,category:event.target.value})} required/></label><label>Description<input maxLength="250" value={expenseCorrectionForm.description} onChange={(event)=>setExpenseCorrectionForm({...expenseCorrectionForm,description:event.target.value})} required/></label><label>Amount ({settings?.currency})<input type="number" min="0.01" step="0.01" value={expenseCorrectionForm.amount} onChange={(event)=>setExpenseCorrectionForm({...expenseCorrectionForm,amount:event.target.value})} required/></label><label>Paid by<select value={expenseCorrectionForm.paymentMethod} onChange={(event)=>setExpenseCorrectionForm({...expenseCorrectionForm,paymentMethod:event.target.value})}><option value="CASH">Cash</option><option value="MPESA">M-Pesa</option><option value="BANK">Bank</option><option value="CARD">Card</option><option value="OTHER">Other</option></select></label><label>Date<input type="date" max={new Date().toISOString().slice(0,10)} value={expenseCorrectionForm.spentOn} onChange={(event)=>setExpenseCorrectionForm({...expenseCorrectionForm,spentOn:event.target.value})} required/></label><label>Reference<input maxLength="120" value={expenseCorrectionForm.reference} onChange={(event)=>setExpenseCorrectionForm({...expenseCorrectionForm,reference:event.target.value})}/></label><label>Reason for correction<input maxLength="250" value={expenseCorrectionForm.reason} onChange={(event)=>setExpenseCorrectionForm({...expenseCorrectionForm,reason:event.target.value})} required/></label><button className="small-action">Save audited correction</button><button type="button" className="text-button" onClick={()=>setEditingExpense(null)}>Cancel</button></form>}{businessExpenses.length ? <div className="kitchen-queue">{businessExpenses.map((expense)=><article className="kitchen-ticket" key={`audit-${expense.id}`}><div><strong>{expense.category} · {settings?.currency} {Number(expense.amount).toFixed(2)}</strong><p>{expense.description} · {expense.branchName} · {expense.spentOn}</p></div><div><button type="button" className="small-action" onClick={()=>{setEditingExpense(expense);setExpenseCorrectionForm({branchId:expense.branchId,category:expense.category,description:expense.description,amount:String(expense.amount),paymentMethod:expense.paymentMethod,reference:expense.reference||'',spentOn:expense.spentOn,reason:''})}}>Correct</button><button type="button" className="small-action" onClick={()=>voidExpense(expense)}>Void</button></div></article>)}</div> : <p className="empty-inline">No active expenses to correct or void.</p>}</section>}
              <section className="pos-panel business-assistant">
                <div className="profile-settings-heading"><div><span className="card-label">BUSINESS AI</span><h3>Ask about this business</h3><p>Answers use a branch-scoped snapshot of products, stock, recent sales, and orders. This assistant cannot change records.</p></div><Sparkles size={20} /></div>
                <form className="inline-form" onSubmit={askBusinessAssistant}><input aria-label="Question for business assistant" maxLength={2000} placeholder="Which products are low on stock?" value={assistantQuestion} onChange={(event) => setAssistantQuestion(event.target.value)} required /><button className="small-action" disabled={assistantBusy}>{assistantBusy ? 'Thinking?' : 'Ask'}</button></form>
                {assistantAnswer && <p className="assistant-answer">{assistantAnswer}</p>}
                <details className="assistant-history"><summary>Recent assistant usage ({assistantHistory.length})</summary>{assistantHistory.length ? <div className="kitchen-queue">{assistantHistory.slice(0,10).map((item)=><article className="kitchen-ticket" key={item.id}><div><strong>{item.status}</strong><p>{item.inputTokens + item.outputTokens} tokens recorded</p><small>{new Date(item.createdAt).toLocaleString()}</small></div></article>)}</div> : <p className="empty-inline">No assistant requests recorded.</p>}<small>Question and answer text are not shown or stored here.</small></details>
              </section>
              <section className="pos-panel personal-ai-assistant"><div className="profile-settings-heading"><div><span className="card-label">PERSONAL AI ASSISTANT</span><h3>Draft a message</h3><p>Save your own tone and boundaries. AI prepares text only; it does not send messages.</p></div><Sparkles size={18}/></div><form className="settings-fields" onSubmit={saveEmailPreference}><label className="checkbox-field"><input type="checkbox" checked={emailNotificationsEnabled} onChange={(event)=>setEmailNotificationsEnabled(event.target.checked)}/>Send business alerts to my email when mail delivery is configured</label><button className="small-action">Save email preference</button></form><form className="settings-fields" onSubmit={savePersonalAiPreferences}><label>Your communication style<input maxLength={500} value={personalAiPreferences.communicationStyle} onChange={(event)=>setPersonalAiPreferences({...personalAiPreferences,communicationStyle:event.target.value})} required/></label><label>Your boundaries<textarea maxLength={1000} value={personalAiPreferences.boundaries} onChange={(event)=>setPersonalAiPreferences({...personalAiPreferences,boundaries:event.target.value})} required/></label><button type="submit" className="small-action">Save my preferences</button></form><PersonalAssistantChat businessId={activeBusinessId}/><form className="settings-fields" onSubmit={generatePersonalDraft}><label>Channel<input maxLength={30} value={personalDraftRequest.channel} onChange={(event)=>setPersonalDraftRequest({...personalDraftRequest,channel:event.target.value})} required/></label><label>Recipient<input maxLength={160} value={personalDraftRequest.recipient} onChange={(event)=>setPersonalDraftRequest({...personalDraftRequest,recipient:event.target.value})} required/></label><label>What should the message say?<textarea maxLength={1000} value={personalDraftRequest.intent} onChange={(event)=>setPersonalDraftRequest({...personalDraftRequest,intent:event.target.value})} required/></label><label>Optional context<textarea maxLength={2000} value={personalDraftRequest.context} onChange={(event)=>setPersonalDraftRequest({...personalDraftRequest,context:event.target.value})}/></label><button type="submit" className="small-action" disabled={personalAiBusy || !activeBusinessId}>{personalAiBusy?'Drafting…':'Create draft'}</button></form>{personalDraft&&<div className="ai-proposal"><strong>Your draft</strong><p className="personal-draft-text">{personalDraft}</p><button type="button" className="small-action" onClick={()=>navigator.clipboard?.writeText(personalDraft).then(()=>setNotice('Draft copied to clipboard.')).catch(()=>setNotice('Select and copy the draft text.'))}>Copy draft</button></div>}<small>AI usage is charged to the currently selected business plan.</small></section>
              {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <section className="pos-panel">
                <div className="profile-settings-heading"><div><span className="card-label">CUSTOMER MESSAGING</span><h3>Conversation handoff</h3><p>Internal conversation records support pause, resume, and human takeover. Meta channel onboarding and webhook delivery are not configured yet.</p></div></div>
                {activeBusiness?.role === 'OWNER' && <section className="ai-proposal"><strong>Official Meta messaging connection</strong><p>Use eligible WhatsApp Business or Instagram professional accounts with the required Meta app permissions. Configure the Meta webhook callback to <code>{window.location.origin}/api/messaging/meta/webhook</code>. Set APP_ENCRYPTION_KEY before saving credentials.</p><form className="settings-fields" onSubmit={saveMessagingChannel}><label>Channel<select value={messagingForm.channel} onChange={(e)=>setMessagingForm({...messagingForm,channel:e.target.value})}><option value="WHATSAPP">WhatsApp Business</option><option value="INSTAGRAM">Instagram</option></select></label><label>Phone number ID / Instagram account ID<input value={messagingForm.externalAccountId} onChange={(e)=>setMessagingForm({...messagingForm,externalAccountId:e.target.value})} required/></label><label>Access token<input type="password" autoComplete="off" value={messagingForm.accessToken} onChange={(e)=>setMessagingForm({...messagingForm,accessToken:e.target.value})} required/></label><label>Meta app secret<input type="password" autoComplete="off" value={messagingForm.appSecret} onChange={(e)=>setMessagingForm({...messagingForm,appSecret:e.target.value})} required/></label><label>Webhook verify token<input type="password" autoComplete="off" value={messagingForm.verifyToken} onChange={(e)=>setMessagingForm({...messagingForm,verifyToken:e.target.value})} required/></label><button className="small-action">Save channel</button></form>{messagingChannels.map((channel)=><p key={channel.channel}><strong>{channel.channel}</strong> ? {channel.externalAccountId} ? {channel.active?'connected':'disconnected'} <button type="button" className="text-button" onClick={()=>disconnectMessagingChannel(channel.channel)}>Disconnect</button></p>)}</section>}
                <form className="settings-fields" onSubmit={createConversation}><label>Channel<select value={conversationForm.channel} onChange={(event) => setConversationForm({ ...conversationForm, channel: event.target.value })}><option value="INTERNAL">Internal preview</option><option value="WHATSAPP">WhatsApp</option><option value="INSTAGRAM">Instagram</option></select></label><label>Customer name<input required maxLength="160" value={conversationForm.contactName} onChange={(event) => setConversationForm({ ...conversationForm, contactName: event.target.value })} /></label><label>External contact ID<input maxLength="190" value={conversationForm.externalContactId} onChange={(event) => setConversationForm({ ...conversationForm, externalContactId: event.target.value })} /></label><label>Initial customer message (for staff draft context)<textarea maxLength={4000} value={conversationForm.initialMessage} onChange={(event) => setConversationForm({ ...conversationForm, initialMessage: event.target.value })} /></label><button className="small-action">Add conversation</button></form>
                {activeBusiness?.role === 'OWNER' && <form className="settings-fields" onSubmit={saveCommunicationPreferences}><label>AI communication style<input maxLength={500} value={communicationPreferences.communicationStyle} onChange={(event) => setCommunicationPreferences({ ...communicationPreferences, communicationStyle: event.target.value })} required /></label><label>Assistant boundaries<textarea maxLength={1000} value={communicationPreferences.boundaries} onChange={(event) => setCommunicationPreferences({ ...communicationPreferences, boundaries: event.target.value })} required /></label><label className="checkbox-field"><input type="checkbox" checked={communicationPreferences.autoReplyEnabled} onChange={(event) => setCommunicationPreferences({ ...communicationPreferences, autoReplyEnabled: event.target.checked })} />Send approved AI replies automatically for active Meta conversations</label><label>Automatic replies per conversation per hour<input type="number" min="1" max="100" value={communicationPreferences.autoReplyLimitPerHour} onChange={(event) => setCommunicationPreferences({ ...communicationPreferences, autoReplyLimitPerHour: Number(event.target.value) })} required /></label><small>AI replies never create orders, payments, refunds, reservations, or commitments. Sensitive requests are escalated to staff automatically.</small><button className="small-action">Save AI preferences</button></form>}
                {conversations.length ? <div className="kitchen-queue">{conversations.map((item) => <article className="kitchen-ticket" key={item.id}><div><strong>{item.contactName} ? {item.channel}</strong><p>{item.status} ? updated {new Date(item.updatedAt).toLocaleString()}</p></div><div><button className="small-action" onClick={() => openConversation(item)}>Open</button> <button className="small-action" onClick={() => setConversationMode(item, 'HUMAN')}>Take over</button> <button className="small-action" onClick={() => setConversationMode(item, item.status === 'PAUSED' ? 'RESUME' : 'PAUSE')}>{item.status === 'PAUSED' ? 'Resume' : 'Pause'}</button></div></article>)}</div> : <p className="empty-inline">No conversations yet.</p>}
                {selectedConversation && <div className="conversation-thread"><h4>{selectedConversation.contactName}</h4>{selectedConversation.status === 'HUMAN' && <button type="button" className="small-action" onClick={draftConversationReply} disabled={draftReplyBusy}>{draftReplyBusy ? 'Drafting?' : 'Draft reply with AI'}</button>}{conversationMessages.map((message) => <p className="report-row" key={message.id}><span><small>{message.senderType} ? {message.direction}</small>{message.body}</span><small>{new Date(message.createdAt).toLocaleString()}</small></p>)}<form className="inline-form" onSubmit={sendConversationReply}><input maxLength={4000} placeholder="Staff reply" value={conversationReply} onChange={(event) => setConversationReply(event.target.value)} required /><button className="small-action">Send staff reply</button></form><small>External replies are sent only when you submit this form, using an active Meta connection and a recent customer message. AI drafts still require staff review.</small></div>}
              </section>}
              {activeBusiness?.role === 'OWNER' && <section className="pos-panel ai-pos-builder"><div className="profile-settings-heading"><div><span className="card-label">AI POS BUILDER</span><h3>Customize this POS</h3><p>Describe the layout you want. AI can change display preferences only; prices, taxes, permissions, stock and checkout rules stay fixed.</p></div><Sparkles size={19}/></div><label>POS starter template<select defaultValue="" onChange={(event)=>applyPlatformPosTemplate(event.target.value)}><option value="">Choose a platform template</option>{posTemplates.map((item)=><option key={item.id} value={item.code}>{item.name}</option>)}</select></label><form className="inline-form" onSubmit={generatePosProposal}><input maxLength={600} placeholder="e.g. Make product lookup compact and keep the cart easy to see" value={posAiRequest} onChange={(event)=>setPosAiRequest(event.target.value)} required/><button className="small-action" disabled={posAiBusy}>{posAiBusy?'Preparing…':'Suggest layout'}</button></form>{posAiProposal?.configuration&&<div className="ai-proposal"><strong>Review AI proposal</strong><p>{posAiProposal.message}</p><p>Layout: {posAiProposal.configuration.layout.replace('_',' ').toLowerCase()} · {posAiProposal.configuration.denseTiles?'compact product tiles':'standard product tiles'} · Scale tools {posAiProposal.configuration.showScaleTools?'shown':'hidden'} · Stock counts {posAiProposal.configuration.showStockCounts?'shown':'hidden'}</p><small>Search label: {posAiProposal.configuration.searchHint}</small><div><button type="button" className="primary-button" onClick={applyPosProposal} disabled={posAiBusy}>Apply POS display settings</button><button type="button" className="text-button" onClick={()=>setPosAiProposal(null)}>Discard</button></div></div>}<div className={`pos-builder-preview pos-layout-${posConfiguration.layout.toLowerCase()} ${posConfiguration.denseTiles?'pos-builder-dense':''}`}><div className="pos-builder-products"><strong>Product catalog</strong><span>Search: {posConfiguration.searchHint}</span><div><i/><i/><i/><i/></div>{posConfiguration.showStockCounts&&<small>Live stock counts shown</small>}</div><div className="pos-builder-cart"><strong>Cart</strong><p>2 items · Total</p><button type="button">Checkout</button></div>{posConfiguration.showScaleTools&&<small>Scale tools shown</small>}</div><small>Current layout: {posConfiguration.layout.replace('_',' ').toLowerCase()}. Only the business owner can generate and apply a configuration.</small></section>}
              <section className="pos-panel">
                <div className="profile-settings-heading"><div><span className="card-label">POINT OF SALE</span><h3>Sell at this business</h3><p>Find a product by name, SKU, or barcode and complete a cash sale.</p></div><div className="pos-location-pickers"><label className="pos-branch-picker">Selling at<select value={posBranchId} onChange={(event) => { setPosBranchId(event.target.value); setCart([]); setSelectedTabId(''); setLastSale(null) }}><option value="">Select branch</option>{branches.map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select></label>{settings?.businessType === 'RESTAURANT' && <label className="pos-branch-picker">Table<select value={selectedTableId} onChange={(event) => { setSelectedTableId(event.target.value); setSelectedTabId('') }} required={settings.businessType === 'RESTAURANT'}><option value="">Select table</option>{restaurantTables.filter((table) => table.active).map((table) => <option key={table.id} value={table.id}>{table.name} · {table.seats} seats</option>)}</select></label>}</div></div>
                {lastSale ? <div className="receipt-print">
                  {settings?.receiptShowLogo && settings?.logoUrl && <img className="receipt-logo" src={settings.logoUrl} alt="Business logo" />}<div className="receipt-brand">{settings?.name || activeBusiness.name}</div><div className="receipt-meta">{inventory?.branches.find((branch) => branch.id === lastSale.branchId)?.name || 'Branch'}<br />Receipt {lastSale.receiptNumber}<br />{new Date(lastSale.createdAt).toLocaleString()}<br />Cashier: {lastSale.cashierName || user?.fullName}</div>
                  <div className="receipt-lines">{lastSale.lines.map((line) => <div className="receipt-line" key={line.id}><span>{line.productName}<small>{line.sku} × {line.quantity} @ {settings?.currency} {Number(line.unitPrice).toFixed(2)}</small>{line.serialNumbers?.length > 0 && <small>Serial / IMEI: {line.serialNumbers.join(', ')}</small>}{line.batches?.map((batch) => <small key={batch.batchNumber}>Batch {batch.batchNumber}: {batch.quantity}</small>)}</span><b>{settings?.currency} {Number(line.lineTotal).toFixed(2)}</b></div>)}</div>
                  <div className="receipt-totals"><div><span>Subtotal</span><b>{settings?.currency} {Number(lastSale.subtotal).toFixed(2)}</b></div>{Number(lastSale.discountAmount) > 0 && <div><span>Discount ({lastSale.discountPercent}%)</span><b>- {settings?.currency} {Number(lastSale.discountAmount).toFixed(2)}</b></div>}<div><span>{settings?.taxName || 'Tax'} ({lastSale.taxRate}%)</span><b>{settings?.currency} {Number(lastSale.taxAmount).toFixed(2)}</b></div>{Number(lastSale.shippingFee||0)>0&&<div><span>Shipping</span><b>{settings?.currency} {Number(lastSale.shippingFee).toFixed(2)}</b></div>}<div className="receipt-total"><span>Total</span><b>{settings?.currency} {Number(lastSale.total).toFixed(2)}</b></div>{lastSale.paymentMethod==='ORDER'?<div><span>Payment</span><b>Settled on customer order</b></div>:lastSale.paymentMethod==='CASH'?<><div><span>Cash received</span><b>{settings?.currency} {Number(lastSale.amountTendered).toFixed(2)}</b></div><div><span>Change</span><b>{settings?.currency} {Number(lastSale.changeDue).toFixed(2)}</b></div></>:<div><span>Payment</span><b>{lastSale.paymentMethod}{lastSale.paymentMethod==='DIGITAL'?' (confirmed externally)':' (confirmed on terminal)'}</b></div>}</div>
                  <p className="receipt-footer">{settings?.receiptFooter || 'Thank you for your business.'}</p><div className="receipt-actions"><button type="button" className="small-action" onClick={() => window.print()}>Print receipt</button><button type="button" className="small-action" onClick={refundLastSale}>Return full sale</button><button type="button" className="text-button" onClick={() => setLastSale(null)}>New sale</button></div>
                </div> : <div className={`pos-layout pos-layout-${posConfiguration.layout.toLowerCase()} ${posConfiguration.denseTiles ? 'pos-dense-tiles' : ''} ${!posConfiguration.showScaleTools ? 'pos-hide-scales' : ''} ${!posConfiguration.showStockCounts ? 'pos-hide-stock' : ''}`}>
                  <div className="pos-catalog"><div className="scale-device-panel"><label>Scale product<select value={scaleVariantId} onChange={(event) => setScaleVariantId(event.target.value)}><option value="">Choose a mass-weighted product</option>{(inventory?.products || []).flatMap((product) => product.variants.filter((variant) => ["kg","g","mg","lb","oz"].includes(variant.unitOfMeasure)).map((variant) => <option key={variant.id} value={variant.id}>{product.name} · {variant.name} ({variant.unitOfMeasure})</option>))}</select></label><label>Baud rate<select value={scaleBaudRate} onChange={(event) => setScaleBaudRate(event.target.value)} disabled={scaleConnected}>{[4800,9600,19200,38400,57600,115200].map((rate) => <option key={rate}>{rate}</option>)}</select></label><label>Default output unit<select value={scaleOutputUnit} onChange={(event) => setScaleOutputUnit(event.target.value)} disabled={scaleConnected}><option value="g">g</option><option value="kg">kg</option><option value="mg">mg</option><option value="lb">lb</option><option value="oz">oz</option></select></label>{scaleConnected ? <button type="button" className="small-action" onClick={disconnectSerialScale}>Disconnect scale</button> : <button type="button" className="small-action" onClick={connectSerialScale}>Connect USB / serial scale</button>}{scaleReading && <><span>Reading: {scaleVariantId ? (() => { const unit=inventory?.products.flatMap((product)=>product.variants).find((variant)=>variant.id===scaleVariantId)?.unitOfMeasure; const value=unit?gramsAsUnit(Number(scaleReading),unit):null; return value===null?`${scaleReading} g`:`${value.toFixed(3)} ${unit}` })() : `${scaleReading} g`}</span><button type="button" className="small-action" disabled={!scaleConnected || Number(scaleReading)<=0} onClick={addScaleReading}>Add current weight</button></>}</div><input className="pos-search" placeholder={posConfiguration.searchHint} value={posSearch} onChange={(event) => setPosSearch(event.target.value)} onKeyDown={handlePosScan} disabled={!posBranchId} />
                    {posResults.length ? <div className="pos-product-grid">{posResults.map(({ product, variant, available }) => <button type="button" className="pos-product-tile" key={variant.id} onClick={() => addToCart(product, variant)}><span className="pos-item-name">{product.name}</span><small>{variant.name}{variant.color || variant.size ? ` · ${[variant.color, variant.size].filter(Boolean).join(' / ')}` : ''} · {variant.sku}</small><span className="pos-item-price">{settings?.currency} {Number(variant.sellingPrice).toFixed(2)} / {variant.unitOfMeasure}</span><span className="pos-item-stock">{available} {variant.unitOfMeasure} available</span></button>)}</div> : <p className="empty-inline">{posBranchId ? 'No in-stock products match your search.' : 'Choose or create a branch to start a sale.'}</p>}
                  </div>
                  <form className="pos-cart" onSubmit={checkout}>
                    <div className="pos-cart-heading"><strong>Current sale</strong><span>{cart.length} {cart.length === 1 ? 'item' : 'items'}</span></div>
                    {cart.length ? <div className="pos-cart-lines">{cart.map((line) => <div className="pos-cart-line-wrap" key={line.variantId}><div className="pos-cart-line"><div className="pos-cart-product"><strong>{line.productName}</strong><small>{line.variantName} · {line.sku}</small></div><input aria-label={`Quantity for ${line.productName}`} type="number" min={line.serialTracked ? '1' : '0.001'} max={line.available} step={line.serialTracked ? '1' : '0.001'} value={line.quantity} onChange={(event) => setCartQuantity(line.variantId, event.target.value)} /><b>{settings?.currency} {(line.unitPrice * line.quantity).toFixed(2)}</b><button type="button" className="remove-cart-line" aria-label={`Remove ${line.productName}`} onClick={() => setCart((current) => current.filter((item) => item.variantId !== line.variantId))}>×</button></div>{line.serialTracked && <input className="serial-entry" placeholder={`Enter ${line.quantity} serial / IMEI numbers separated by commas`} value={line.serialInput} onChange={(event) => setCart((current) => current.map((item) => item.variantId === line.variantId ? { ...item, serialInput: event.target.value } : item))} />}{settings?.businessType === 'RESTAURANT' && !selectedTabId && <input className="serial-entry" maxLength={300} placeholder="Kitchen note (e.g. no onions)" value={line.kitchenNote || ''} onChange={(event) => setCartKitchenNote(line.variantId, event.target.value)} />}</div>)}</div> : <p className="empty-inline pos-cart-empty">Add products from the catalog to begin.</p>}
                    <div className="pos-discount"><label>Discount % {['CASHIER','SALESPERSON'].includes(activeBusiness.role) && <small>(manager or owner required)</small>}</label><input type="number" min="0" max="100" step="0.01" value={discountPercent} disabled={['CASHIER','SALESPERSON'].includes(activeBusiness.role)} onChange={(event) => setDiscountPercent(event.target.value)} /></div>
                    <div className="pos-totals"><div><span>Subtotal</span><b>{settings?.currency} {posTotals.subtotal.toFixed(2)}</b></div>{posTotals.discount > 0 && <div><span>Discount</span><b>- {settings?.currency} {posTotals.discount.toFixed(2)}</b></div>}<div><span>{settings?.taxName || 'Tax'} ({settings?.taxRate || 0}%)</span><b>{settings?.currency} {posTotals.tax.toFixed(2)}</b></div><div className="pos-grand-total"><span>Total</span><b>{settings?.currency} {posTotals.total.toFixed(2)}</b></div></div>
                    <label>Payment method<select value={posPaymentMethod} onChange={(event) => { setPosPaymentMethod(event.target.value); setCashTendered('') }}><option value="CASH" disabled={!settings?.acceptCash}>Cash</option><option value="CARD" disabled={!settings?.acceptCard}>Card</option><option value="DIGITAL" disabled={!settings?.acceptDigital}>Digital payment</option></select></label>
                    {posPaymentMethod === 'CASH' ? <><label className="cash-entry">Cash received<input type="number" min={posTotals.total} step="0.01" value={cashTendered} onChange={(event) => setCashTendered(event.target.value)} placeholder={posTotals.total.toFixed(2)} required /></label><button type="button" className="exact-cash-button" onClick={() => setCashTendered(posTotals.total.toFixed(2))}>Use exact amount</button></> : <><label>Payment reference (optional)<input maxLength="120" value={posPaymentReference} onChange={(event) => setPosPaymentReference(event.target.value)} placeholder="Pesapal terminal / payment reference" /></label><small className="form-hint">For Pesapal Sabi, enter the same merchant reference used on the terminal. DY verifies the provider notification against the recorded sale amount and currency.</small></>}
                    {!settings?.acceptCash && !settings?.acceptCard && !settings?.acceptDigital && <p className="empty-inline">Enable at least one payment method in business settings.</p>}
                    {settings?.businessType === 'RESTAURANT' && !selectedTabId && <button type="button" className="small-action" disabled={loading || !cart.length || !selectedTableId} onClick={sendToKitchen}>Send items to kitchen</button>}
                    <button className="primary-button pos-checkout" disabled={loading || !cart.length || !posBranchId || (posPaymentMethod==='CASH'?!settings?.acceptCash:posPaymentMethod==='CARD'?!settings?.acceptCard:!settings?.acceptDigital) || (settings?.businessType === 'RESTAURANT' && (!selectedTableId || (posPaymentMethod==='CASH'&&!cashTendered)))}>{loading ? 'Completing sale…' : selectedTabId ? 'Settle open table tab' : `Complete ${posPaymentMethod === 'DIGITAL' ? 'digital' : posPaymentMethod.toLowerCase()} sale`}</button>
                  </form>
                </div>}
              </section>
              {settings?.businessType === 'RESTAURANT' && <section className="restaurant-panel">
                <div className="profile-settings-heading"><div><span className="card-label">RESTAURANT SERVICE</span><h3>Tables, open tabs & kitchen</h3><p>Send itemized orders with preparation notes before payment, reserve stock, then settle the full tab at checkout.</p></div></div>
                {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <form className="restaurant-table-form" onSubmit={addRestaurantTable}><input placeholder="Table name" maxLength="60" value={restaurantTableName} onChange={(event) => setRestaurantTableName(event.target.value)} required /><input type="number" min="1" value={restaurantTableSeats} onChange={(event) => setRestaurantTableSeats(event.target.value)} required /><button className="small-action">Add table</button></form>}
                <div className="restaurant-tables">{restaurantTables.map((table) => <span className="restaurant-table-chip" key={table.id}>{table.name}<small>{table.seats} seats</small></span>)}{!restaurantTables.length && <p className="empty-inline">Add tables for this branch. Select a table before charging a restaurant sale.</p>}</div>
                <h4>Open table tabs</h4>{restaurantTabs.length ? <div className="kitchen-queue">{restaurantTabs.map((tab) => <article className="kitchen-ticket" key={tab.id}><div><strong>{tab.tableName} · {tab.items.length} order lines</strong><p>{tab.items.map((line) => `${line.quantity} × ${line.productName}`).join(', ')}</p><small>Opened {new Date(tab.openedAt).toLocaleTimeString()}</small></div><div><button className="small-action" onClick={() => loadRestaurantTab(tab)}>Settle</button><button className="small-action" onClick={() => { setSelectedTableId(tab.tableId); setSelectedTabId(''); setCart([]) }}>Add items</button>{(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <button className="small-action" onClick={() => cancelRestaurantTab(tab)}>Cancel</button>}</div></article>)}</div> : <p className="empty-inline">No open table tabs.</p>}
                <h4>Kitchen queue</h4>{(tabKitchenTickets.length + kitchenTickets.length) ? <div className="kitchen-queue">{[...tabKitchenTickets, ...kitchenTickets].map((ticket) => <article className="kitchen-ticket" key={ticket.id}><div><strong>{ticket.tableName || 'Takeaway'} · {ticket.receiptNumber || 'Open tab order'}</strong><p>{ticket.items}</p><small>{ticket.status} · {new Date(ticket.createdAt).toLocaleTimeString()}</small></div>{ticket.status === 'PENDING' && <button className="small-action" onClick={() => changeKitchenStatus(ticket, 'PREPARING')}>Start preparing</button>}{ticket.status === 'PREPARING' && <button className="small-action" onClick={() => changeKitchenStatus(ticket, 'READY')}>Mark ready</button>}{ticket.status === 'READY' && <button className="small-action" onClick={() => changeKitchenStatus(ticket, 'SERVED')}>Mark served</button>}</article>)}</div> : <p className="empty-inline">No active kitchen tickets for this branch.</p>}
              </section>}
              <section className="restaurant-panel operations-panel">
                <div className="profile-settings-heading"><div><span className="card-label">CUSTOMER OPERATIONS</span><h3>Customers, orders & payments</h3><p>Keep customer contacts, track simple order status, and review recent POS payments.</p></div></div>
                <div className="operations-grid">
                  <form className="inventory-mini-form" onSubmit={addCustomer}><strong>Add customer</strong><input placeholder="Customer name" maxLength="160" value={customerForm.name} onChange={(event) => setCustomerForm({ ...customerForm, name: event.target.value })} required /><input type="email" placeholder="Email (optional)" value={customerForm.email} onChange={(event) => setCustomerForm({ ...customerForm, email: event.target.value })} /><input placeholder="Phone (optional)" value={customerForm.phone} onChange={(event) => setCustomerForm({ ...customerForm, phone: event.target.value })} /><button className="small-action">Save customer</button><small>{customers.length} customers</small></form>
                  <form className="inventory-mini-form" onSubmit={addCustomerOrder}>
                    <strong>Record customer order</strong>
                    <select value={customerOrderForm.customerId} onChange={(event) => setCustomerOrderForm({ ...customerOrderForm, customerId: event.target.value })} required><option value="">Select customer</option>{customers.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select>
                    <select value={posBranchId} onChange={(event) => setPosBranchId(event.target.value)} required><option value="">Select branch</option>{branches.map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select>
                    <div className="order-line-entry"><input type="number" min="0" max="100" step="0.01" aria-label="Discount percent" placeholder="Discount %" value={customerOrderForm.discountPercent} onChange={(event) => setCustomerOrderForm((current) => ({ ...current, discountPercent: event.target.value }))} /><input type="number" min="0" step="0.01" aria-label="Shipping fee" placeholder="Shipping fee" value={customerOrderForm.shippingFee} onChange={(event) => setCustomerOrderForm((current) => ({ ...current, shippingFee: event.target.value }))} /></div>
                    {customerOrderForm.lines.map((line, index) => <div className="order-line-entry" key={index}>
                      <select value={line.variantId} onChange={(event) => setCustomerOrderForm((current) => ({ ...current, lines: current.lines.map((item, row) => row === index ? { ...item, variantId: event.target.value } : item) }))} required><option value="">Select product</option>{inventory?.products.flatMap((product) => product.variants.map((variant) => <option key={variant.id} value={variant.id}>{product.name} — {variant.name}</option>))}</select>
                      <input type="number" min="0.001" step="0.001" aria-label="Order quantity" placeholder="Quantity" value={line.quantity} onChange={(event) => setCustomerOrderForm((current) => ({ ...current, lines: current.lines.map((item, row) => row === index ? { ...item, quantity: event.target.value } : item) }))} required />
                      {customerOrderForm.lines.length > 1 && <button type="button" className="text-button" onClick={() => setCustomerOrderForm((current) => ({ ...current, lines: current.lines.filter((_, row) => row !== index) }))}>Remove</button>}
                    </div>)}
                    <button type="button" className="text-button" onClick={() => setCustomerOrderForm((current) => ({ ...current, lines: [...current.lines, { variantId: '', quantity: '1' }] }))}>Add another item</button>
                    <button className="small-action" disabled={!customers.length}>Create order</button><small>Catalog prices and the business tax rate ({settings?.taxRate || 0}%) are server checked. Shipping is a fixed fee and is excluded from item refunds.</small>
                  </form>
                </div>
                {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && inventory && <>
                  <form className="inventory-mini-form purchase-order-form" onSubmit={createPurchase}>
                    <strong>Create a supplier purchase draft</strong>
                    <select value={purchaseForm.supplierId} onChange={(event) => setPurchaseForm({ ...purchaseForm, supplierId: event.target.value })} required><option value="">Select supplier</option>{inventory.suppliers.map((supplier) => <option key={supplier.id} value={supplier.id}>{supplier.name}</option>)}</select>
                    {purchaseForm.lines.map((line, index) => <div className="purchase-line-entry" key={index}>
                      <select value={line.variantId} onChange={(event) => setPurchaseForm((current) => ({ ...current, lines: current.lines.map((item, row) => row === index ? { ...item, variantId: event.target.value } : item) }))} required><option value="">Select product / variant</option>{inventory.products.flatMap((product) => product.variants.map((variant) => <option key={variant.id} value={variant.id}>{product.name} ? {variant.name} ({variant.sku})</option>))}</select>
                      <input type="number" min="0.001" step="0.001" placeholder="Quantity ordered" value={line.quantity} onChange={(event) => setPurchaseForm((current) => ({ ...current, lines: current.lines.map((item, row) => row === index ? { ...item, quantity: event.target.value } : item) }))} required />
                      <input type="number" min="0" step="0.01" placeholder="Unit cost" value={line.unitCost} onChange={(event) => setPurchaseForm((current) => ({ ...current, lines: current.lines.map((item, row) => row === index ? { ...item, unitCost: event.target.value } : item) }))} required />
                      {purchaseForm.lines.length > 1 && <button type="button" className="text-button" onClick={() => setPurchaseForm((current) => ({ ...current, lines: current.lines.filter((_, row) => row !== index) }))}>Remove</button>}
                    </div>)}
                    <button type="button" className="text-button" onClick={() => setPurchaseForm((current) => ({ ...current, lines: [...current.lines, { variantId: '', quantity: '1', unitCost: '0', batchNumber: '', expiryDate: '', serialNumbers: '' }] }))}>Add another product</button>
                    <button className="small-action" disabled={!inventory.suppliers.length || !purchaseForm.lines.every((line) => line.variantId) || !!pendingPurchase}>Save draft</button>
                  </form>
                  {pendingPurchase && <div className="inventory-mini-form purchase-order-form"><strong>{pendingPurchase.orderNumber} ? {pendingPurchase.status.replace('_', ' ')}</strong>{purchaseReceiptLines.map((line, index) => {
                    const variant = inventory.products.flatMap((product) => product.variants).find((item) => item.id === line.variantId)
                    const outstanding = Number(pendingPurchase.lines.find((item) => item.id === line.purchaseOrderItemId)?.quantity || 0) - Number(pendingPurchase.lines.find((item) => item.id === line.purchaseOrderItemId)?.receivedQuantity || 0)
                    return <div className="purchase-receipt-line" key={line.purchaseOrderItemId}><strong>{variant?.name || 'Purchase line'}</strong><small>{outstanding} still outstanding</small><input type="number" min="0" max={outstanding} step="0.001" placeholder="Received now (0 to skip)" value={line.quantity} onChange={(event) => setPurchaseReceiptLines((current) => current.map((item, row) => row === index ? { ...item, quantity: event.target.value } : item))} />{variant?.batchTracked && <div className="inline-form"><input placeholder="Batch number" value={line.batchNumber} onChange={(event) => setPurchaseReceiptLines((current) => current.map((item, row) => row === index ? { ...item, batchNumber: event.target.value } : item))} /><input type="date" value={line.expiryDate} onChange={(event) => setPurchaseReceiptLines((current) => current.map((item, row) => row === index ? { ...item, expiryDate: event.target.value } : item))} /></div>}{variant?.serialTracked && <input placeholder="Serial / IMEI numbers, comma separated" value={line.serialNumbers} onChange={(event) => setPurchaseReceiptLines((current) => current.map((item, row) => row === index ? { ...item, serialNumbers: event.target.value } : item))} />}</div>
                  })}{pendingPurchase.status === 'DRAFT' ? <button type="button" className="small-action" onClick={() => approvePurchase(pendingPurchase)}>Approve purchase</button> : <button type="button" className="small-action" onClick={receivePendingPurchase}>Record receipt</button>}</div>}
                </>}
                {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <><h4>Purchase orders & accounts payable</h4>{purchaseOrders.length ? <div className="kitchen-queue">{purchaseOrders.map((order) => <article className="kitchen-ticket" key={order.id}><div><strong>{order.orderNumber} · {order.status.replace('_', ' ')}</strong><p>{settings?.currency} {Number(order.total).toFixed(2)} ordered · {settings?.currency} {Number(order.receivedTotal).toFixed(2)} received · {settings?.currency} {Number(order.returnedTotal||0).toFixed(2)} credited · {settings?.currency} {Number(order.paidTotal).toFixed(2)} paid · {settings?.currency} {Number(order.balanceDue).toFixed(2)} payable</p>{Number(order.supplierCredit||0)>0&&<small>Supplier credit balance: {settings?.currency} {Number(order.supplierCredit).toFixed(2)}</small>}<small>{order.lines.reduce((sum, line) => sum + Number(line.quantity) - Number(line.receivedQuantity), 0)} units outstanding</small></div>{order.status === 'DRAFT' && <button className="small-action" onClick={() => approvePurchase(order)}>Approve</button>}{['APPROVED','PARTIALLY_RECEIVED'].includes(order.status) && <button className="small-action" onClick={() => resumePurchase(order)}>Open receipt</button>}{['PARTIALLY_RECEIVED','RECEIVED'].includes(order.status)&&order.lines.some((line)=>Number(line.receivedQuantity)>Number(line.returnedQuantity||0))&&<button className="small-action" onClick={()=>returnSupplierGoods(order)}>Return to supplier</button>}{Number(order.balanceDue)>0 && <><button className="small-action" onClick={() => recordSupplierPayment(order)}>Pay supplier</button>{purchaseOrders.some((candidate)=>candidate.supplierId===order.supplierId&&candidate.id!==order.id&&Number(candidate.supplierCredit||0)>0)&&<button className="small-action" onClick={()=>applySupplierCredit(order)}>Apply supplier credit</button>}</>}</article>)}</div> : <p className="empty-inline">No purchase orders recorded.</p>}</>}
                <h4>Recent sales and returns</h4>{recentSales.length ? <div className="kitchen-queue">{recentSales.slice(0, 8).map((sale) => <article className="kitchen-ticket" key={sale.id}><div><strong>{sale.receiptNumber}</strong><p>{settings?.currency} {Number(sale.total).toFixed(2)}</p><small>{new Date(sale.createdAt).toLocaleString()}</small></div><button className="small-action" onClick={() => openReceipt(sale.id)}>Open receipt / return</button></article>)}</div> : <p className="empty-inline">Completed sales will appear here.</p>}
                {settings?.businessType === 'ELECTRONICS' && <><h4>Warranty claims</h4><form className="warranty-claim-form" onSubmit={createWarrantyClaim}><input placeholder="Sold serial / IMEI" maxLength="120" value={warrantyForm.serialNumber} onChange={(event) => setWarrantyForm({ ...warrantyForm, serialNumber: event.target.value })} required /><input placeholder="Issue reported" maxLength="500" value={warrantyForm.issue} onChange={(event) => setWarrantyForm({ ...warrantyForm, issue: event.target.value })} required /><button className="small-action">Open claim</button></form>{warrantyClaims.length ? <div className="kitchen-queue">{warrantyClaims.map((claim) => <article className="kitchen-ticket" key={claim.id}><div><strong>{claim.serialNumber} · {claim.status.replace('_', ' ')}</strong><p>{claim.issue}</p>{claim.resolution && <small>{claim.resolution}</small>}{claim.replacementSerialNumber && <small>Replacement serial / IMEI: {claim.replacementSerialNumber}</small>}</div>{claim.status === 'OPEN' && <><button className="small-action" onClick={() => updateWarrantyClaim(claim, 'IN_REPAIR')}>Start repair</button><button className="small-action" onClick={() => updateWarrantyClaim(claim, 'RESOLVED')}>Resolve</button><button className="small-action" onClick={() => updateWarrantyClaim(claim, 'REPLACED')}>Replace</button></>}{claim.status === 'IN_REPAIR' && <><button className="small-action" onClick={() => updateWarrantyClaim(claim, 'RESOLVED')}>Resolve</button><button className="small-action" onClick={() => updateWarrantyClaim(claim, 'REPLACED')}>Replace</button></>}</article>)}</div> : <p className="empty-inline">No warranty claims recorded.</p>}</>}
                <h4>Customer orders</h4>{customerOrders.length ? <div className="kitchen-queue">{customerOrders.map((order) => <article className="kitchen-ticket" key={order.id}><div><strong>{order.orderNumber} · {customers.find((item) => item.id === order.customerId)?.name || 'Customer'}</strong><p>{settings?.currency} {Number(order.total).toFixed(2)}</p>{order.deliveryMethod==='DELIVERY'&&<small>Delivery · {order.deliveryAddress}</small>}<small>Paid {settings?.currency} {Number(order.paidTotal || 0).toFixed(2)} · Balance {settings?.currency} {(Number(order.total) - Number(order.paidTotal || 0)).toFixed(2)}</small><small>{order.status} · {new Date(order.createdAt).toLocaleDateString()}</small></div>{order.status === 'OPEN' && <button className="small-action" onClick={() => updateCustomerOrder(order, 'CONFIRMED')}>Confirm</button>}{order.status === 'CONFIRMED' && <button className="small-action" onClick={() => updateCustomerOrder(order, 'PROCESSING')}>Start</button>}{order.status === 'PROCESSING' && Number(order.paidTotal || 0) >= Number(order.total) && <button className="small-action" onClick={() => fulfillCustomerOrder(order)}>Fulfill via POS</button>}{!['CANCELLED','RETURNED','COMPLETED'].includes(order.status) && Number(order.paidTotal || 0) < Number(order.total) && <button className="small-action" onClick={() => recordOrderPayment(order)}>Record payment</button>}{['COMPLETED','PARTIALLY_RETURNED'].includes(order.status)&&order.fulfilledSaleId?<button className="small-action" onClick={()=>openReceipt(order.fulfilledSaleId)}>Open POS receipt / return</button>:['COMPLETED','PARTIALLY_RETURNED'].includes(order.status)&&<button className="small-action" onClick={()=>returnCustomerOrder(order)}>Return remaining</button>}</article>)}</div> : <p className="empty-inline">No customer orders yet.</p>}
                <h4>Recent payments</h4>{payments.length ? <div className="operations-payments">{payments.slice(0, 8).map((payment) => <div key={payment.id}><span>{payment.type} · {payment.method}<small>{new Date(payment.createdAt).toLocaleString()}</small></span><strong>{settings?.currency} {Number(payment.amount).toFixed(2)}</strong></div>)}</div> : <p className="empty-inline">POS payments appear here after a sale.</p>}
              </section>
              <section className="inventory-panel">
                <div className="profile-settings-heading"><div><span className="card-label">CATALOG & STOCK</span><h3>Products and inventory</h3><p>Product details are shared by this business; stock stays separate by branch.</p></div><span className="count-badge">{inventory?.products.length || 0} products</span></div>
                {!inventory ? <p className="empty-inline">Loading inventory…</p> : <>
                  {(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <>
                    <div className="inventory-reference-grid">
                      <form className="inventory-mini-form" onSubmit={(event) => { event.preventDefault(); addInventoryItem('categories', { name: categoryName }, () => setCategoryName('')) }}><strong>Categories</strong><div className="inline-form"><input placeholder="New category" maxLength="100" value={categoryName} onChange={(event) => setCategoryName(event.target.value)} required /><button className="small-action" disabled={loading}>Add</button></div><small>{inventory.categories.map((item) => item.name).join(' · ') || 'None added'}</small></form>
                      <form className="inventory-mini-form" onSubmit={(event) => { event.preventDefault(); addInventoryItem('brands', { name: brandName }, () => setBrandName('')) }}><strong>Brands</strong><div className="inline-form"><input placeholder="New brand" maxLength="100" value={brandName} onChange={(event) => setBrandName(event.target.value)} required /><button className="small-action" disabled={loading}>Add</button></div><small>{inventory.brands.map((item) => item.name).join(' · ') || 'None added'}</small></form>
                      <form className="inventory-mini-form supplier-mini" onSubmit={(event) => { event.preventDefault(); addInventoryItem('suppliers', supplierForm, () => setSupplierForm({ name: '', email: '', phone: '' })) }}><strong>Suppliers</strong><div className="supplier-fields"><input placeholder="Supplier name" maxLength="150" value={supplierForm.name} onChange={(event) => setSupplierForm({ ...supplierForm, name: event.target.value })} required /><input type="email" placeholder="Email (optional)" maxLength="254" value={supplierForm.email} onChange={(event) => setSupplierForm({ ...supplierForm, email: event.target.value })} /><input placeholder="Phone (optional)" maxLength="40" value={supplierForm.phone} onChange={(event) => setSupplierForm({ ...supplierForm, phone: event.target.value })} /><button className="small-action" disabled={loading}>Add supplier</button></div><small>{inventory.suppliers.map((item) => item.name).join(' · ') || 'None added'}</small></form>
                    </div>
                    <form className="product-create-form" onSubmit={createProduct}>
                      <strong>Add a product and first variant</strong>
                      <div className="product-input-grid">
                        <input placeholder="Product name" maxLength="180" value={productForm.name} onChange={(event) => setProductForm({ ...productForm, name: event.target.value })} required />
                        <select value={productForm.categoryId} onChange={(event) => setProductForm({ ...productForm, categoryId: event.target.value })}><option value="">No category</option>{inventory.categories.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select>
                        <select value={productForm.brandId} onChange={(event) => setProductForm({ ...productForm, brandId: event.target.value })}><option value="">No brand</option>{inventory.brands.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select>
                        <input placeholder="Variant (e.g. Blue / M)" maxLength="120" value={productForm.variantName} onChange={(event) => setProductForm({ ...productForm, variantName: event.target.value })} />
                        <input placeholder="SKU (unique)" maxLength="80" value={productForm.sku} onChange={(event) => setProductForm({ ...productForm, sku: event.target.value })} required />
                        <input placeholder="Barcode (optional)" maxLength="120" value={productForm.barcode} onChange={(event) => setProductForm({ ...productForm, barcode: event.target.value })} />
                        <input type="number" min="0" step="0.01" placeholder="Cost price" value={productForm.costPrice} onChange={(event) => setProductForm({ ...productForm, costPrice: event.target.value })} required />
                        <input type="number" min="0" step="0.01" placeholder="Selling price" value={productForm.sellingPrice} onChange={(event) => setProductForm({ ...productForm, sellingPrice: event.target.value })} required />
                        <input type="number" min="0" step="0.001" placeholder="Low stock alert at" value={productForm.lowStockLevel} onChange={(event) => setProductForm({ ...productForm, lowStockLevel: event.target.value })} required />
                        <input className="product-description" placeholder="Description (optional)" maxLength="500" value={productForm.description} onChange={(event) => setProductForm({ ...productForm, description: event.target.value })} />
                        <label className="product-description">Product image URL or uploaded image<input type="text" placeholder="https://... or upload a JPEG/PNG" maxLength="1000" value={productForm.imageUrl} onChange={(event) => setProductForm({ ...productForm, imageUrl: event.target.value })} /></label>
                        <label className="product-description">{imageUploading ? 'Uploading image…' : 'Upload image (JPEG/PNG, max 6 MB)'}<input type="file" accept="image/jpeg,image/png" disabled={imageUploading} onChange={uploadProductImage} /></label>
                        {productForm.imageUrl && <img src={productForm.imageUrl} alt="Product preview" style={{ width: '100%', maxHeight: 180, objectFit: 'contain', borderRadius: 12 }} />}
                        {settings?.businessType === 'FASHION' && <><input placeholder="Color" maxLength="60" value={productForm.color} onChange={(event) => setProductForm({ ...productForm, color: event.target.value })} /><input placeholder="Size" maxLength="60" value={productForm.size} onChange={(event) => setProductForm({ ...productForm, size: event.target.value })} /></>}
                        {settings?.businessType === 'SUPERMARKET' && <select value={productForm.unitOfMeasure} onChange={(event) => setProductForm({ ...productForm, unitOfMeasure: event.target.value })}><option value="each">Each</option><option value="kg">Kilogram (kg)</option><option value="g">Gram (g)</option><option value="mg">Milligram (mg)</option><option value="lb">Pound (lb)</option><option value="oz">Ounce (oz)</option><option value="l">Litre (L)</option><option value="ml">Millilitre (ml)</option></select>}
                        {settings?.businessType === 'SUPERMARKET' && <><input inputMode="numeric" pattern="[0-9]{2}" maxLength="2" placeholder="Scale barcode prefix (e.g. 22)" value={productForm.scaleBarcodePrefix} onChange={(event) => setProductForm({ ...productForm, scaleBarcodePrefix: event.target.value.replace(/\D/g, '').slice(0, 2) })} /><input inputMode="numeric" pattern="[0-9]{5}" maxLength="5" placeholder="Scale PLU (5 digits)" value={productForm.scalePlu} onChange={(event) => setProductForm({ ...productForm, scalePlu: event.target.value.replace(/\D/g, '').slice(0, 5) })} /><select value={productForm.scaleBarcodeMode} onChange={(event) => setProductForm({ ...productForm, scaleBarcodeMode: event.target.value })}><option value="WEIGHT">Weight encoded</option><option value="PRICE">Price encoded</option></select><small className="product-description">EAN-13 uses prefix + PLU + 5-digit payload + check digit. Choose whether the payload is grams or total price in cents.</small></>}
                        {['PHARMACY', 'BEAUTY_COSMETICS'].includes(settings?.businessType) && <label className="industry-setting"><input type="checkbox" checked={productForm.batchTracked || ['PHARMACY', 'BEAUTY_COSMETICS'].includes(settings.businessType)} onChange={(event) => setProductForm({ ...productForm, batchTracked: event.target.checked })} /> Track {settings.businessType === 'PHARMACY' ? 'medicine' : 'cosmetics'} batches and expiry dates</label>}
                        {['ELECTRONICS', 'HARDWARE'].includes(settings?.businessType) && <><label className="industry-setting"><input type="checkbox" checked={productForm.serialTracked || ['ELECTRONICS', 'HARDWARE'].includes(settings.businessType)} onChange={(event) => setProductForm({ ...productForm, serialTracked: event.target.checked })} /> Track {settings.businessType === 'HARDWARE' ? 'serial / asset ID' : 'serial / IMEI'} per unit</label><input type="number" min="0" max="120" placeholder="Warranty months" value={productForm.warrantyMonths} onChange={(event) => setProductForm({ ...productForm, warrantyMonths: event.target.value })} /></>}
                      </div>
                      <button className="small-action" disabled={loading}>Save product</button>
                    </form>
                    <form className="stock-entry-form" onSubmit={recordStock}>
                      <strong>Receive stock or adjust a count</strong>
                      <select value={stockForm.branchId} onChange={(event) => setStockForm({ ...stockForm, branchId: event.target.value })} required><option value="">Select branch</option>{inventory.branches.map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select>
                      <select value={stockForm.variantId} onChange={(event) => setStockForm({ ...stockForm, variantId: event.target.value })} required><option value="">Select product / variant</option>{inventory.products.flatMap((product) => product.variants.map((variant) => <option key={variant.id} value={variant.id}>{product.name} — {variant.name} ({variant.sku})</option>))}</select>
                      <select value={stockForm.movementType} onChange={(event) => setStockForm({ ...stockForm, movementType: event.target.value, supplierId: '' })}><option value="RECEIVE">Receive quantity</option><option value="ADJUSTMENT">Set counted quantity</option></select>
                      <input type="number" min="0" step="0.001" placeholder={stockForm.movementType === 'RECEIVE' ? 'Quantity received' : 'Counted quantity'} value={stockForm.quantity} onChange={(event) => setStockForm({ ...stockForm, quantity: event.target.value })} required />
                      {inventory.products.flatMap((product) => product.variants).find((variant) => variant.id === stockForm.variantId)?.batchTracked && stockForm.movementType === 'RECEIVE' && <><input placeholder="Batch / lot number" maxLength="100" value={stockForm.batchNumber} onChange={(event) => setStockForm({ ...stockForm, batchNumber: event.target.value })} required /><input type="date" min={new Date().toISOString().slice(0, 10)} value={stockForm.expiryDate} onChange={(event) => setStockForm({ ...stockForm, expiryDate: event.target.value })} required /></>}
                      {inventory.products.flatMap((product) => product.variants).find((variant) => variant.id === stockForm.variantId)?.serialTracked && stockForm.movementType === 'RECEIVE' && <input className="serial-entry" placeholder="Serial / IMEI numbers separated by commas" value={stockForm.serialNumbers} onChange={(event) => setStockForm({ ...stockForm, serialNumbers: event.target.value })} required />}
                      {stockForm.movementType === 'RECEIVE' && <select value={stockForm.supplierId} onChange={(event) => setStockForm({ ...stockForm, supplierId: event.target.value })}><option value="">No supplier linked</option>{inventory.suppliers.map((supplier) => <option key={supplier.id} value={supplier.id}>{supplier.name}</option>)}</select>}
                      <input placeholder="Reason / reference" maxLength="300" value={stockForm.reason} onChange={(event) => setStockForm({ ...stockForm, reason: event.target.value })} required />
                      <button className="small-action" disabled={loading}>Save stock movement</button>
                    </form>
                  </>}
                  <div className="inventory-product-list">{inventory.products.length ? inventory.products.map((product) => <article className="inventory-product-card" key={product.id}>
                    <div className="inventory-product-heading"><div><strong>{product.name}</strong><small>{[product.categoryName, product.brandName].filter(Boolean).join(' · ') || product.description || 'No category or brand'}</small></div>{(['OWNER','ADMINISTRATOR','MANAGER'].includes(activeBusiness?.role)) && <button type="button" className="text-button" onClick={() => setVariantForm({ productId: product.id, name: '', sku: '', barcode: '', costPrice: '0', sellingPrice: '0', lowStockLevel: '0', color: '', size: '', unitOfMeasure: settings?.businessType === 'SUPERMARKET' ? 'kg' : 'each', batchTracked: false, serialTracked: false, warrantyMonths: 0, scaleBarcodePrefix: '', scalePlu: '', scaleBarcodeMode: 'WEIGHT' })}>Add variant</button>}</div>
                    {product.variants.map((variant) => <div className="inventory-variant-row" key={variant.id}><div className="variant-description"><strong>{variant.name}{variant.color || variant.size ? ` · ${[variant.color, variant.size].filter(Boolean).join(' / ')}` : ''}</strong><small>{variant.sku}{variant.barcode ? ` · ${variant.barcode}` : ''} · {variant.unitOfMeasure} · Price {variant.sellingPrice}{variant.scalePlu ? ` · scale ${variant.scaleBarcodePrefix}/${variant.scalePlu}` : ''}{variant.batchTracked ? ' · batch / expiry tracked' : ''}{variant.serialTracked ? ` · serial / IMEI · ${variant.warrantyMonths}m warranty` : ''}</small>{(variant.batchTracked || variant.serialTracked) && (activeBusiness?.role === "OWNER" || activeBusiness?.role === "MANAGER") && <button type="button" className="text-button" onClick={() => createInventoryRecall(product, variant)}>Recall stock</button>}</div><div className="variant-stock-list">{variant.stock.map((stock) => <span key={stock.branchId}>{stock.branchName}: <b>{stock.quantity}</b>{Number(variant.lowStockLevel) > 0 && Number(stock.quantity) <= Number(variant.lowStockLevel) ? <i className="low-stock-label">Low</i> : null}{stock.serialNumbers.length > 0 ? <small>{stock.serialNumbers.length} serials in stock</small> : null}{stock.batches.filter((batch) => Number(batch.quantity) > 0).map((batch) => <small key={batch.batchNumber}>{batch.batchNumber} · expires {batch.expiryDate} · {batch.quantity} left</small>)}</span>)}</div></div>)}
                    {variantForm.productId === product.id && <form className="variant-inline-form" onSubmit={createVariant}><input placeholder="Variant name" value={variantForm.name} onChange={(event) => setVariantForm({ ...variantForm, name: event.target.value })} required /><input placeholder="SKU" value={variantForm.sku} onChange={(event) => setVariantForm({ ...variantForm, sku: event.target.value })} required /><input type="number" min="0" step="0.01" placeholder="Cost" value={variantForm.costPrice} onChange={(event) => setVariantForm({ ...variantForm, costPrice: event.target.value })} required /><input type="number" min="0" step="0.01" placeholder="Price" value={variantForm.sellingPrice} onChange={(event) => setVariantForm({ ...variantForm, sellingPrice: event.target.value })} required />{settings?.businessType === 'SUPERMARKET' && <><select value={variantForm.unitOfMeasure} onChange={(event) => setVariantForm({ ...variantForm, unitOfMeasure: event.target.value })}><option value="kg">Kilogram (kg)</option><option value="g">Gram (g)</option><option value="mg">Milligram (mg)</option><option value="lb">Pound (lb)</option><option value="oz">Ounce (oz)</option></select><input inputMode="numeric" pattern="[0-9]{2}" maxLength="2" placeholder="Scale prefix" value={variantForm.scaleBarcodePrefix} onChange={(event) => setVariantForm({ ...variantForm, scaleBarcodePrefix: event.target.value.replace(/\D/g, '').slice(0, 2) })} /><input inputMode="numeric" pattern="[0-9]{5}" maxLength="5" placeholder="5-digit PLU" value={variantForm.scalePlu} onChange={(event) => setVariantForm({ ...variantForm, scalePlu: event.target.value.replace(/\D/g, '').slice(0, 5) })} /><select value={variantForm.scaleBarcodeMode} onChange={(event) => setVariantForm({ ...variantForm, scaleBarcodeMode: event.target.value })}><option value="WEIGHT">Weight encoded</option><option value="PRICE">Price encoded</option></select></>}<button className="small-action" disabled={loading}>Save variant</button><button className="text-button" type="button" onClick={() => setVariantForm({ ...variantForm, productId: '' })}>Cancel</button></form>}
                  </article>) : <p className="empty-inline">No products yet. Add a category or brand if you use them, then create the first product.</p>}</div>
                  <div className="movement-history"><h4>Tracked stock recalls</h4>{inventoryRecalls.length ? <div className="kitchen-queue">{inventoryRecalls.map((recall) => <article className="kitchen-ticket" key={recall.id}><div><strong>{recall.productName} · {recall.variantName} · {recall.trackingType} {recall.trackingCode}</strong><p>{recall.reason} · {recall.branchName || "All branches"} · {recall.status}</p><small>{recall.heldQuantity} units currently on hand in the recalled trace</small>{recall.affectedSales.length ? recall.affectedSales.map((sale) => <small key={sale.saleId}>Receipt {sale.receiptNumber} · {sale.customerName} · {new Date(sale.soldAt).toLocaleDateString()}</small>) : <small>No matching sale receipts were found.</small>}</div></article>)}</div> : <p className="empty-inline">No tracked stock recalls recorded.</p>}</div><div className="movement-history"><h4>Recent stock movement history</h4>{inventory.movements.length ? <div className="movement-table-wrap"><table className="movement-table"><thead><tr><th>When</th><th>Product / SKU</th><th>Branch</th><th>Type</th><th>Change</th><th>On hand</th><th>Reason</th></tr></thead><tbody>{inventory.movements.map((movement) => <tr key={movement.id}><td>{new Date(movement.createdAt).toLocaleString()}</td><td>{movement.productName}<small>{movement.sku}</small></td><td>{movement.branchName}</td><td>{movement.movementType}</td><td>{Number(movement.quantityDelta) > 0 ? '+' : ''}{movement.quantityDelta}</td><td>{movement.quantityAfter}</td><td>{movement.reason}{movement.supplierName ? <small>{movement.supplierName}</small> : null}</td></tr>)}</tbody></table></div> : <p className="empty-inline">No stock movements recorded yet.</p>}</div>
                </>}
              </section>
              <div className="next-step-note"><div className="sparkle-icon"><Sparkles size={17} /></div><div><strong>Stock stays isolated by business and branch</strong><span>Every receive or count adjustment updates the branch balance and writes a movement history record.</span></div><span className="coming-soon">STEP 4</span></div>
            </>
          )}
        </section>
        {activeBusinessId && <BusinessActivityFeed businessId={activeBusinessId} />}
        {activeBusinessId && <BusinessDataTables businessId={activeBusinessId} role={activeBusiness?.role || ''} />}
      </main>

      {showCreate && (
        <div className="modal-backdrop" onMouseDown={(event) => event.target === event.currentTarget && setShowCreate(false)}>
          <form className="modal-card" onSubmit={createBusiness}>
            <button className="modal-close" type="button" onClick={() => setShowCreate(false)}>·</button>
            <div className="modal-icon"><Building2 size={21} /></div>
            <span className="eyebrow">NEW WORKSPACE</span>
            <h2>Create a business</h2>
            <p>Each business has its own products, sales, and team.</p>
            <label htmlFor="business-name">Business name</label>
            <input id="business-name" autoFocus maxLength="150" placeholder="e.g. Northstar Electronics" value={businessName} onChange={(event) => setBusinessName(event.target.value)} />
            <label htmlFor="new-business-type">Business type</label>
            <select id="new-business-type" value={newBusinessType} onChange={(event) => setNewBusinessType(event.target.value)}><option value="GENERAL_RETAIL">General retail</option><option value="RESTAURANT">Restaurant / café</option><option value="PHARMACY">Pharmacy</option><option value="FASHION">Fashion / clothing</option><option value="SUPERMARKET">Supermarket / grocery</option><option value="ELECTRONICS">Electronics</option><option value="HARDWARE">Hardware</option><option value="BEAUTY_COSMETICS">Beauty & cosmetics</option><option value="OTHER">Other</option></select>
            <p className="form-hint">We’ll create a main branch, a matching POS layout and an editable website draft. Restaurants also start with 10 tables. With an OpenAI key, AI personalizes the POS and website draft now.</p>
            <button className="primary-button modal-submit" disabled={loading || !businessName.trim()}>{loading ? 'Creating…' : 'Create business'}<ArrowRight size={16} /></button>
          </form>
        </div>
      )}
    </div>
  )
}

function AuthScreen({ mode, setMode, form, setForm, onSubmit, loading, error }) {
  const registering = mode === 'register'
  return (
    <main className="auth-page">
      <div className="auth-decoration decor-one" /><div className="auth-decoration decor-two" />
      <section className="auth-card">
        <div className="brand-lockup auth-brand"><div className="brand-mark"><Command size={19} strokeWidth={2.5} /></div><div><strong>DY Commerce</strong><span>One account. Every business.</span></div></div>
        <div className="auth-heading"><span className="eyebrow"><span className="eyebrow-line" /> YOUR COMMERCE WORKSPACE</span><h1>{registering ? 'Start with one account.' : 'Welcome back.'}</h1><p>{registering ? 'Create an account, then add the businesses you manage.' : 'Sign in to switch between your businesses.'}</p></div>
        {error && <div className="alert error-alert">{error}</div>}
        <form className="auth-form" onSubmit={onSubmit}>
          {registering && <label>Full name<input autoComplete="name" maxLength="120" required value={form.fullName} onChange={(event) => setForm({ ...form, fullName: event.target.value })} placeholder="Your name" /></label>}
          <label>Email address<input autoComplete="email" type="email" maxLength="254" required value={form.email} onChange={(event) => setForm({ ...form, email: event.target.value })} placeholder="you@example.com" /></label>
          <label>Password<input autoComplete={registering ? 'new-password' : 'current-password'} type="password" minLength={registering ? 10 : 1} maxLength="72" required value={form.password} onChange={(event) => setForm({ ...form, password: event.target.value })} placeholder={registering ? 'At least 10 characters' : 'Your password'} /></label>
          <button className="primary-button auth-submit" disabled={loading}>{loading ? 'Please wait…' : registering ? 'Create account' : 'Sign in'}<ArrowRight size={17} /></button>
        </form>
        <div className="auth-switch">{registering ? 'Already have an account?' : 'New to DY Commerce?'} <button onClick={() => setMode(registering ? 'login' : 'register')}>{registering ? 'Sign in' : 'Create account'}</button></div>
        <div className="auth-footnote"><ShieldCheck size={15} /> Each business workspace stays private to its members.</div>
      </section>
    </main>
  )
}

function WelcomeEmpty({ onCreate }) {
  return (
    <div className="empty-state">
      <div className="empty-art"><div className="empty-art-back" /><div className="empty-art-front"><Building2 size={30} /></div><span className="empty-spark spark-a">?</span><span className="empty-spark spark-b">?</span></div>
      <span className="eyebrow"><span className="eyebrow-line" /> YOUR FIRST STEP</span>
      <h1>Bring your businesses<br /><span>together.</span></h1>
      <p>Create your first business workspace. You can add more whenever you need, all with the same account.</p>
      <button className="primary-button" onClick={onCreate}><Plus size={17} /> Create your first business</button>
      <div className="empty-footnote"><ShieldCheck size={15} /> Your business data stays separated.</div>
    </div>
  )
}

export default App






