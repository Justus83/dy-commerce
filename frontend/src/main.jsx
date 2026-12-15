import React from 'react'
import { createRoot } from 'react-dom/client'
import App from './App.jsx'
import Storefront from './Storefront.jsx'
import SiteEditor from './SiteEditor.jsx'
import SitePage from './SitePage.jsx'
import InviteAccept from './InviteAccept.jsx'
import './styles.css'

const storefrontMatch = window.location.pathname.match(/^\/store\/([0-9a-f-]+)\/?$/i)
const editorMatch = window.location.pathname.match(/^\/website\/([0-9a-f-]+)\/edit\/?$/i)
const siteMatch = window.location.pathname.match(/^\/site\/([0-9a-f-]+)\/([a-z0-9-]+)\/?$/i)
const customDomainSite = !storefrontMatch && !editorMatch && !siteMatch && window.location.hostname.includes('.') && window.location.hostname !== 'localhost' && window.location.hostname !== '127.0.0.1'
const invite = window.location.pathname === '/invite'
createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    {storefrontMatch ? <Storefront businessId={storefrontMatch[1]} /> : editorMatch ? <SiteEditor businessId={editorMatch[1]} /> : invite ? <InviteAccept /> : siteMatch ? <SitePage businessId={siteMatch[1]} slug={siteMatch[2]} /> : customDomainSite ? <SitePage slug={window.location.pathname.replace(/^\/+|\/+$/g, '') || 'home'} customDomain /> : <App />}
  </React.StrictMode>,
)
