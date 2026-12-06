import React, { useState } from 'react';
import ReactDOM from 'react-dom/client';

type Auth = { accessToken: string; refreshToken: string; role: string; tenantId: string; };

async function api(path: string, options: RequestInit = {}) {
  const response = await fetch(`/api${path}`, { ...options, headers: { 'Content-Type': 'application/json', ...(options.headers ?? {}) } });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(body.code ?? `HTTP ${response.status}`);
  return body;
}

function App() {
  const [email, setEmail] = useState('owner@pos.test');
  const [password, setPassword] = useState('OwnerPass1');
  const [auth, setAuth] = useState<Auth | null>(null);
  const [message, setMessage] = useState('');
  const [tenantName, setTenantName] = useState('Test Cafe');
  const [gstin, setGstin] = useState('27AAPFU0939F1ZV');

  const bootstrap = async () => {
    try { await api('/auth/bootstrap', { method: 'POST', body: JSON.stringify({ email, password }) }); setMessage('Super Admin created. Login now.'); }
    catch (error) { setMessage(error instanceof Error ? error.message : 'Bootstrap failed'); }
  };

  const login = async () => {
    try {
      const result = await api('/auth/login', { method: 'POST', body: JSON.stringify({ principal: email, password }) });
      setAuth(result); setMessage(`Logged in as ${result.role}`);
    } catch (error) { setMessage(error instanceof Error ? error.message : 'Login failed'); }
  };

  const createTenant = async () => {
    if (!auth) return;
    try {
      const result = await api('/platform/tenants', {
        method: 'POST',
        headers: { Authorization: `Bearer ${auth.accessToken}` },
        body: JSON.stringify({ businessName: tenantName, legalName: tenantName, gstin, stateCode: '27', address: 'Mumbai', phone: '9876543210', email: 'admin@testcafe.local', timezone: 'Asia/Kolkata', taxMode: 'INCLUSIVE' })
      });
      setMessage(`Tenant created: ${result.slug}`);
    } catch (error) { setMessage(error instanceof Error ? error.message : 'Tenant creation failed'); }
  };

  return (
    <main style={{ minHeight: '100vh', background: '#f4f1ea', color: '#17212b', fontFamily: 'system-ui', padding: '2rem' }}>
      <section style={{ maxWidth: 720, margin: '0 auto', background: 'white', borderRadius: 16, padding: '2rem', boxShadow: '0 12px 40px rgba(23,33,43,.12)' }}>
        <h1>Multi-Tenant POS</h1>
        <p>M1 test console</p>
        <label>Email<br/><input value={email} onChange={event => setEmail(event.target.value)} style={{width:'100%',padding:'12px',marginTop:8}} /></label>
        <label style={{display:'block',marginTop:16}}>Password<br/><input type="password" value={password} onChange={event => setPassword(event.target.value)} style={{width:'100%',padding:'12px',marginTop:8}} /></label>
        <div style={{display:'flex',gap:12,marginTop:16}}>
          <button onClick={bootstrap} style={{padding:'12px 18px'}}>Bootstrap Super Admin</button>
          <button onClick={login} style={{padding:'12px 18px'}}>Login</button>
        </div>
        {auth?.role === 'SUPER_ADMIN' && <div style={{marginTop:24,borderTop:'1px solid #ddd',paddingTop:20}}>
          <h2>Create Tenant</h2>
          <label>Business name<br/><input value={tenantName} onChange={event => setTenantName(event.target.value)} style={{width:'100%',padding:'12px',marginTop:8}} /></label>
          <label style={{display:'block',marginTop:16}}>GSTIN (Maharashtra)<br/><input value={gstin} onChange={event => setGstin(event.target.value)} style={{width:'100%',padding:'12px',marginTop:8}} /></label>
          <button onClick={createTenant} style={{marginTop:16,padding:'12px 18px'}}>Create Tenant</button>
        </div>}
        {message && <p role="status" style={{marginTop:20,padding:12,background:'#eef5ef',borderRadius:8}}>{message}</p>}
      </section>
    </main>
  );
}

ReactDOM.createRoot(document.getElementById('root')!).render(<React.StrictMode><App /></React.StrictMode>);
