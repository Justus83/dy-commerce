import { useEffect, useMemo, useState } from 'react'
import { api } from './api.js'

const canDesign = (role) => ['OWNER', 'ADMINISTRATOR'].includes(role)

export default function BusinessDataTables({ businessId, role }) {
  const [tables, setTables] = useState([])
  const [tableId, setTableId] = useState('')
  const [records, setRecords] = useState([])
  const [recordId, setRecordId] = useState('')
  const [values, setValues] = useState({})
  const [editFields, setEditFields] = useState([])
  const [tableName, setTableName] = useState('')
  const [description, setDescription] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const selected = useMemo(() => tables.find((item) => item.id === tableId) || null, [tables, tableId])

  async function loadTables(preferred = '') {
    const result = await api(`/api/businesses/${businessId}/data-tables`)
    setTables(result)
    const nextId = preferred || (result.some((item) => item.id === tableId) ? tableId : result[0]?.id || '')
    setTableId(nextId)
  }

  useEffect(() => { setTables([]); setTableId(''); setRecords([]); setError(''); loadTables().catch((e) => setError(e.message)) }, [businessId])
  useEffect(() => {
    if (!selected) { setRecords([]); return }
    setTableName(selected.name); setDescription(selected.description || ''); setEditFields(selected.fields.map((field) => ({ ...field, optionsText: (field.options || []).join(', ') }))); setRecordId(''); setValues({})
    api(`/api/businesses/${businessId}/data-tables/${selected.id}/records`).then(setRecords).catch((e) => setError(e.message))
  }, [businessId, selected?.id])

  async function generateTables() {
    setBusy(true); setError(''); setNotice('')
    try { const result = await api(`/api/businesses/${businessId}/data-tables/generate`, { method: 'POST', body: {} }); setTables(result); setTableId(result[0]?.id || ''); setNotice('AI created supplemental table definitions. Review and edit their fields before adding records.') }
    catch (e) { setError(e.message) } finally { setBusy(false) }
  }

  async function saveSchema(event) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('')
    try { const fields = editFields.map(({ optionsText, ...field }) => ({ ...field, options: field.type === 'SELECT' ? optionsText.split(',').map((value) => value.trim()).filter(Boolean) : [] })); const updated = await api(`/api/businesses/${businessId}/data-tables/${selected.id}`, { method: 'PUT', body: { tableName, description, fields } }); setTables((current) => current.map((item) => item.id === updated.id ? updated : item)); setNotice('Table definition saved. Existing records remain stored.') }
    catch (e) { setError(e.message || 'The table fields could not be saved.') } finally { setBusy(false) }
  }

  function editRecord(record) { setRecordId(record.id); setValues(Object.fromEntries(selected.fields.filter((field) => Object.hasOwn(record.data, field.key)).map((field) => [field.key, record.data[field.key]]))) }
  function resetRecord() { setRecordId(''); setValues({}) }
  async function saveRecord(event) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('')
    try {
      const endpoint = `/api/businesses/${businessId}/data-tables/${selected.id}/records${recordId ? `/${recordId}` : ''}`
      const saved = await api(endpoint, { method: recordId ? 'PUT' : 'POST', body: { data: values } })
      setRecords((current) => recordId ? current.map((row) => row.id === saved.id ? saved : row) : [saved, ...current]); resetRecord(); setNotice(recordId ? 'Record updated.' : 'Record added.')
      setTables((current) => current.map((item) => item.id === selected.id ? { ...item, recordCount: item.recordCount + (recordId ? 0 : 1) } : item))
    } catch (e) { setError(e.message) } finally { setBusy(false) }
  }

  async function archiveRecord(id) {
    setError('')
    try { await api(`/api/businesses/${businessId}/data-tables/${selected.id}/records/${id}`, { method: 'DELETE' }); setRecords((rows) => rows.filter((row) => row.id !== id)); setTables((rows) => rows.map((item) => item.id === selected.id ? { ...item, recordCount: Math.max(0, item.recordCount - 1) } : item)); if (recordId === id) resetRecord() }
    catch (e) { setError(e.message) }
  }

  return <section className="pos-panel ai-data-tables">
    <div className="profile-settings-heading"><div><span className="card-label">AI BUSINESS TABLES</span><h3>Business-specific tables</h3><p>These tables and records belong only to the currently selected business. AI can propose supplemental tables for this industry. Edit their fields, then add and update records. Core products, stock, sales and orders stay in the regular commerce system.</p></div>{canDesign(role) && <button type="button" className="small-action" onClick={generateTables} disabled={busy}>{busy ? 'Preparing…' : 'Generate tables with AI'}</button>}</div>
    {tables.length > 0 && <label>Choose a table<select value={tableId} onChange={(e) => setTableId(e.target.value)}>{tables.map((item) => <option key={item.id} value={item.id}>{item.name} · {item.recordCount} records</option>)}</select></label>}
    {!tables.length && <p className="empty-inline">No supplemental tables yet. The owner or administrator can ask AI to create industry-specific ones.</p>}
    {selected && <>
      <p className="data-table-description">{selected.description}</p>
      {canDesign(role) && <details className="table-schema-editor"><summary>Edit table name, description and fields</summary><form className="settings-fields" onSubmit={saveSchema}><label>Table name<input maxLength="120" value={tableName} onChange={(e) => setTableName(e.target.value)} required /></label><label>Description<input maxLength="500" value={description} onChange={(e) => setDescription(e.target.value)} /></label><div className="custom-table-fields">{editFields.map((field, index) => <fieldset className="custom-table-field" key={`${field.key}-${index}`}><legend>Field {index + 1}</legend><label>Field key<input maxLength="40" pattern="[a-z][a-z0-9_]{0,39}" value={field.key} onChange={(e) => setEditFields((items) => items.map((item, row) => row === index ? { ...item, key: e.target.value } : item))} required /></label><label>Label<input maxLength="80" value={field.label} onChange={(e) => setEditFields((items) => items.map((item, row) => row === index ? { ...item, label: e.target.value } : item))} required /></label><label>Type<select value={field.type} onChange={(e) => setEditFields((items) => items.map((item, row) => row === index ? { ...item, type: e.target.value } : item))}>{['TEXT','NUMBER','DATE','BOOLEAN','EMAIL','SELECT'].map((type) => <option key={type}>{type}</option>)}</select></label><label className="checkbox-field"><input type="checkbox" checked={field.required} onChange={(e) => setEditFields((items) => items.map((item, row) => row === index ? { ...item, required: e.target.checked } : item))} /> Required</label>{field.type === 'SELECT' && <label>Choices, separated by commas<input value={field.optionsText} onChange={(e) => setEditFields((items) => items.map((item, row) => row === index ? { ...item, optionsText: e.target.value } : item))} required /></label>}<button type="button" className="text-button" onClick={() => setEditFields((items) => items.filter((_, row) => row !== index))}>Remove field</button></fieldset>)}</div><button type="button" className="text-button" onClick={() => setEditFields((items) => [...items, { key: `field_${items.length + 1}`, label: 'New field', type: 'TEXT', required: false, options: [], optionsText: '' }])}>Add field</button><button className="small-action" disabled={busy}>Save table definition</button></form></details>}
      <form className="settings-fields custom-table-record-form" onSubmit={saveRecord}><h4>{recordId ? 'Edit record' : 'Add record'}</h4>{selected.fields.map((field) => <label key={field.key}>{field.label}{field.type === 'SELECT' ? <select required={field.required} value={values[field.key] ?? ''} onChange={(e) => setValues({ ...values, [field.key]: e.target.value })}><option value="">Choose…</option>{field.options.map((option) => <option key={option}>{option}</option>)}</select> : field.type === 'BOOLEAN' ? <input type="checkbox" checked={Boolean(values[field.key])} onChange={(e) => setValues({ ...values, [field.key]: e.target.checked })} /> : <input type={field.type === 'NUMBER' ? 'number' : field.type === 'DATE' ? 'date' : field.type === 'EMAIL' ? 'email' : 'text'} step={field.type === 'NUMBER' ? 'any' : undefined} maxLength={field.type === 'TEXT' ? 1000 : undefined} value={values[field.key] ?? ''} required={field.required} onChange={(e) => setValues({ ...values, [field.key]: e.target.value })} />}</label>)}<div><button className="small-action" disabled={busy}>{recordId ? 'Save record' : 'Add record'}</button>{recordId && <button type="button" className="text-button" onClick={resetRecord}>Cancel</button>}</div></form>
      <h4>Records ({records.length})</h4>{records.length ? <div className="kitchen-queue">{records.map((row) => <article className="kitchen-ticket" key={row.id}><div>{selected.fields.map((field) => row.data[field.key] !== undefined && <p key={field.key}><strong>{field.label}: </strong>{String(row.data[field.key])}</p>)}<small>Updated {new Date(row.updatedAt).toLocaleString()}</small></div><div><button type="button" className="small-action" onClick={() => editRecord(row)}>Edit</button><button type="button" className="text-button" onClick={() => archiveRecord(row.id)}>Remove</button></div></article>)}</div> : <p className="empty-inline">No records yet.</p>}
    </>}
    {error && <p className="store-error">{error}</p>}{notice && <p>{notice}</p>}
  </section>
}
