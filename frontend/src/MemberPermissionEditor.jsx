import { useState } from 'react'
import { api } from './api.js'

export default function MemberPermissionEditor({ businessId, memberId }) {
  const [open, setOpen] = useState(false)
  const [permissions, setPermissions] = useState([])
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')

  async function toggle() {
    const next = !open
    setOpen(next)
    setMessage('')
    if (next && permissions.length === 0) {
      setBusy(true)
      try { setPermissions(await api(`/api/businesses/${businessId}/members/${memberId}/permissions`)) }
      catch (error) { setMessage(error.message) }
      finally { setBusy(false) }
    }
  }

  async function save() {
    setBusy(true)
    setMessage('')
    try {
      const values = Object.fromEntries(permissions.map((permission) => [permission.code, permission.allowed]))
      setPermissions(await api(`/api/businesses/${businessId}/members/${memberId}/permissions`, { method: 'PUT', body: { permissions: values } }))
      setMessage('Permissions saved.')
    } catch (error) { setMessage(error.message) }
    finally { setBusy(false) }
  }

  return <div className="member-permission-editor">
    <button type="button" className="text-button" onClick={toggle}>{open ? 'Hide permissions' : 'Permissions'}</button>
    {open && <div className="member-permission-panel">
      <strong>Member permissions</strong>
      {busy && permissions.length === 0 ? <small>Loading…</small> : permissions.map((item) => <label key={item.code}>
        <input type="checkbox" checked={item.allowed} onChange={(event) => setPermissions((current) => current.map((permission) => permission.code === item.code ? { ...permission, allowed: event.target.checked } : permission))} />
        <span>{item.label}<small>{item.customized ? 'Customized' : `Role default: ${item.roleDefault ? 'allowed' : 'not allowed'}`}</small></span>
      </label>)}
      <button type="button" className="small-action" disabled={busy || !permissions.length} onClick={save}>Save permissions</button>
      {message && <small role="status">{message}</small>}
    </div>}
  </div>
}
