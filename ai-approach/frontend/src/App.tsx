import { useDeferredValue, useMemo, useState } from 'react'
import {
  Activity,
  AlertTriangle,
  CheckCircle2,
  ChevronRight,
  Clock3,
  Filter,
  RefreshCw,
  Search,
  ServerCrash,
  Sparkles,
  ThumbsDown,
  ThumbsUp,
  XCircle,
} from 'lucide-react'
import {
  Area,
  AreaChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import './App.css'

type HealthStatus = 'healthy' | 'degraded' | 'unhealthy' | 'unknown'

interface Integration {
  id: string
  tenant: string
  provider: string
  operation: string
  status: HealthStatus
  reason: string
  reasonCodes: string[]
  errorRate: number
  requestVolume: number
  p95Latency: number
  lastSuccess: string
  lastEvent: string
  telemetryReceived: string
  trend: { time: string; errors: number; latency: number }[]
  explanation?: {
    summary: string
    likelyCauses: string[]
    suggestedChecks: string[]
    generatedAt: string
  }
}

const integrations: Integration[] = [
  {
    id: 'payroll-northstar', tenant: 'Northstar Labs', provider: 'Payroll', operation: 'employee_upsert', status: 'unhealthy',
    reason: 'Repeated authentication failures', reasonCodes: ['AUTH_FAILURES_REPEATED', 'NO_RECENT_SUCCESS'], errorRate: 18.7,
    requestVolume: 1248, p95Latency: 842, lastSuccess: 'Today, 08:42 AM', lastEvent: '2 min ago', telemetryReceived: '2 min ago',
    trend: Array.from({ length: 12 }, (_, i) => ({ time: `${i * 2}:00`, errors: [2, 3, 4, 7, 8, 12, 16, 19, 17, 21, 19, 18][i], latency: [420, 438, 450, 560, 610, 680, 760, 810, 790, 860, 840, 842][i] })),
    explanation: {
      summary: 'Payroll authentication failures have persisted across 18.7% of requests in the selected hour, with no successful request in the latest window.',
      likelyCauses: ['Expired OAuth client credentials', 'Tenant permissions changed outside the integration configuration'],
      suggestedChecks: ['Verify the credential expiration date', 'Compare recent 401/403 responses with the tenant configuration'], generatedAt: 'Today, 09:14 AM',
    },
  },
  {
    id: 'esign-contoso', tenant: 'Contoso Health', provider: 'E-signature', operation: 'send_document', status: 'degraded',
    reason: 'Error rate is above the warning threshold', reasonCodes: ['ERROR_RATE_HIGH', 'LATENCY_ELEVATED'], errorRate: 6.2,
    requestVolume: 286, p95Latency: 1280, lastSuccess: 'Today, 09:06 AM', lastEvent: '4 min ago', telemetryReceived: '4 min ago',
    trend: Array.from({ length: 12 }, (_, i) => ({ time: `${i * 2}:00`, errors: [1, 1, 2, 2, 3, 3, 4, 5, 6, 5, 7, 6][i], latency: [640, 700, 720, 800, 850, 980, 1050, 1100, 1180, 1220, 1260, 1280][i] })),
  },
  {
    id: 'ats-acme', tenant: 'Acme Manufacturing', provider: 'ATS', operation: 'candidate_sync', status: 'healthy',
    reason: 'Success rate and latency are within limits', reasonCodes: ['WITHIN_CONFIGURED_LIMITS'], errorRate: 0.4,
    requestVolume: 894, p95Latency: 318, lastSuccess: 'Today, 09:12 AM', lastEvent: '1 min ago', telemetryReceived: '1 min ago',
    trend: Array.from({ length: 12 }, (_, i) => ({ time: `${i * 2}:00`, errors: [0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0][i], latency: [290, 300, 305, 310, 300, 318, 312, 315, 308, 320, 316, 318][i] })),
  },
  {
    id: 'directory-fabrikam', tenant: 'Fabrikam Inc.', provider: 'Directory Sync', operation: 'user_directory', status: 'unknown',
    reason: 'Telemetry is stale for this provider', reasonCodes: ['TELEMETRY_STALE', 'LOW_SAMPLE_SIZE'], errorRate: 0,
    requestVolume: 12, p95Latency: 0, lastSuccess: 'Yesterday, 06:20 PM', lastEvent: '3 hours ago', telemetryReceived: '3 hours ago',
    trend: Array.from({ length: 12 }, (_, i) => ({ time: `${i * 2}:00`, errors: 0, latency: i < 8 ? 240 + i * 5 : 0 })),
  },
]

const statusMeta: Record<HealthStatus, { label: string; icon: typeof CheckCircle2 }> = {
  healthy: { label: 'Healthy', icon: CheckCircle2 }, degraded: { label: 'Degraded', icon: AlertTriangle },
  unhealthy: { label: 'Unhealthy', icon: XCircle }, unknown: { label: 'Unknown', icon: Clock3 },
}

function App() {
  const [statusFilter, setStatusFilter] = useState<'all' | HealthStatus>('all')
  const [providerFilter, setProviderFilter] = useState('all')
  const [search, setSearch] = useState('')
  const deferredSearch = useDeferredValue(search)
  const [selectedId, setSelectedId] = useState(integrations[0].id)
  const [window, setWindow] = useState('1 hour')
  const [feedback, setFeedback] = useState<string | null>(null)

  const filtered = useMemo(() => {
    const term = deferredSearch.toLowerCase()
    return integrations.filter((item) =>
      (statusFilter === 'all' || item.status === statusFilter) &&
      (providerFilter === 'all' || item.provider === providerFilter) &&
      (!term || `${item.tenant} ${item.provider} ${item.id}`.toLowerCase().includes(term))
    ).sort((a, b) => ['unhealthy', 'degraded', 'unknown', 'healthy'].indexOf(a.status) - ['unhealthy', 'degraded', 'unknown', 'healthy'].indexOf(b.status))
  }, [statusFilter, providerFilter, deferredSearch])

  const selected = integrations.find((item) => item.id === selectedId) ?? integrations[0]
  const providers = [...new Set(integrations.map((item) => item.provider))]

  return (
    <div className="app-shell">
      <aside className="sidebar" aria-label="Primary navigation">
        <div className="brand"><div className="brand-mark"><Activity size={19} /></div><span>PulseOps</span></div>
        <nav>
          <button className="nav-item active"><Activity size={18} /> Integrations</button>
          <button className="nav-item"><AlertTriangle size={18} /> Alerts <span className="nav-count">3</span></button>
          <button className="nav-item"><ServerCrash size={18} /> Event logs</button>
        </nav>
        <div className="environment"><span>Environment</span><strong>Production</strong></div>
      </aside>

      <main>
        <header className="topbar">
          <div><p className="eyebrow">Operations dashboard</p><h1>Integration health</h1></div>
          <div className="topbar-actions">
            <button className="icon-button" aria-label="Refresh data"><RefreshCw size={18} /></button>
            <button className="avatar" aria-label="Open profile">VM</button>
          </div>
        </header>

        <section className="summary-grid" aria-label="Health summary">
          {(['unhealthy', 'degraded', 'healthy', 'unknown'] as HealthStatus[]).map((status) => {
            const count = integrations.filter((item) => item.status === status).length
            const Icon = statusMeta[status].icon
            return <button key={status} className={`summary-card ${status}`} onClick={() => setStatusFilter(status)}>
              <div className="summary-icon"><Icon size={18} /></div>
              <div><strong>{count}</strong><span>{statusMeta[status].label}</span></div>
            </button>
          })}
        </section>

        <section className="filters" aria-label="Filters">
          <label className="search-field"><Search size={17} /><input value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Search tenant or integration" /></label>
          <label><Filter size={16} /><select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value as 'all' | HealthStatus)}>
            <option value="all">All statuses</option><option value="healthy">Healthy</option><option value="degraded">Degraded</option><option value="unhealthy">Unhealthy</option><option value="unknown">Unknown</option>
          </select></label>
          <label><select value={providerFilter} onChange={(event) => setProviderFilter(event.target.value)}>
            <option value="all">All providers</option>{providers.map((provider) => <option key={provider}>{provider}</option>)}
          </select></label>
          <label><select value={window} onChange={(event) => setWindow(event.target.value)}><option>15 minutes</option><option>1 hour</option><option>24 hours</option><option>7 days</option></select></label>
        </section>

        <section className="content-grid">
          <div className="integration-list">
            <div className="section-heading"><div><h2>Integrations</h2><p>{filtered.length} of {integrations.length} integrations</p></div></div>
            <div className="table-header"><span>Integration</span><span>Status</span><span>Error rate</span><span>p95</span><span /></div>
            {filtered.map((item) => {
              const Icon = statusMeta[item.status].icon
              return <button key={item.id} className={`integration-row ${selected.id === item.id ? 'selected' : ''}`} onClick={() => { setSelectedId(item.id); setFeedback(null) }}>
                <div className="integration-name"><span className="provider-icon">{item.provider.charAt(0)}</span><div><strong>{item.tenant}</strong><span>{item.provider} · {item.operation}</span></div></div>
                <div className={`status-badge ${item.status}`}><Icon size={15} />{statusMeta[item.status].label}</div>
                <strong className="metric-value">{item.errorRate.toFixed(1)}%</strong>
                <strong className="metric-value">{item.p95Latency ? `${item.p95Latency} ms` : '—'}</strong>
                <ChevronRight size={17} className="row-arrow" />
              </button>
            })}
            {filtered.length === 0 && <div className="empty-state">No integrations match these filters.</div>}
          </div>

          <aside className="detail-panel">
            <div className="detail-heading">
              <div><p>Selected integration</p><h2>{selected.tenant}</h2><span>{selected.provider} · {selected.operation}</span></div>
              <div className={`status-badge large ${selected.status}`}><span />{statusMeta[selected.status].label}</div>
            </div>

            <div className="evidence-block">
              <p className="block-label">Deterministic evaluation</p>
              <h3>{selected.reason}</h3>
              <div className="reason-codes">{selected.reasonCodes.map((code) => <code key={code}>{code}</code>)}</div>
              <div className="evidence-grid">
                <div><span>Error rate</span><strong>{selected.errorRate.toFixed(1)}%</strong></div>
                <div><span>Requests</span><strong>{selected.requestVolume.toLocaleString()}</strong></div>
                <div><span>Last success</span><strong>{selected.lastSuccess}</strong></div>
                <div><span>Telemetry</span><strong>{selected.telemetryReceived}</strong></div>
              </div>
            </div>

            <div className="chart-block">
              <div className="chart-heading"><div><p className="block-label">Trend</p><h3>Error rate and latency</h3></div><span>{window}</span></div>
              <div className="chart" aria-label="Error and latency trend chart">
                <ResponsiveContainer width="100%" height="100%">
                  <AreaChart data={selected.trend} margin={{ left: -24, right: 8, top: 8, bottom: 0 }}>
                    <defs><linearGradient id="errorFill" x1="0" y1="0" x2="0" y2="1"><stop offset="5%" stopColor="#dc2626" stopOpacity={0.22}/><stop offset="95%" stopColor="#dc2626" stopOpacity={0}/></linearGradient></defs>
                    <CartesianGrid stroke="#e9edf3" vertical={false}/><XAxis dataKey="time" tick={{ fontSize: 11, fill: '#7a8599' }} axisLine={false} tickLine={false}/><YAxis tick={{ fontSize: 11, fill: '#7a8599' }} axisLine={false} tickLine={false}/>
                    <Tooltip/><Area type="monotone" dataKey="errors" stroke="#dc2626" strokeWidth={2} fill="url(#errorFill)" name="Error rate"/>
                  </AreaChart>
                </ResponsiveContainer>
              </div>
            </div>

            {selected.status !== 'healthy' && selected.status !== 'unknown' ? <div className="ai-panel">
              <div className="ai-heading"><div className="ai-icon"><Sparkles size={17}/></div><div><p>AI advisory</p><h3>{selected.explanation ? 'Investigation guidance' : 'Explanation unavailable'}</h3></div></div>
              {selected.explanation ? <>
                <p className="advisory-label">Advisory hypothesis — not a confirmed diagnosis</p>
                <p className="ai-summary">{selected.explanation.summary}</p>
                <div className="ai-columns">
                  <div><h4>Likely causes</h4><ul>{selected.explanation.likelyCauses.map((cause) => <li key={cause}>{cause}</li>)}</ul></div>
                  <div><h4>Suggested checks</h4><ul>{selected.explanation.suggestedChecks.map((check) => <li key={check}>{check}</li>)}</ul></div>
                </div>
                <div className="ai-footer"><span>Generated {selected.explanation.generatedAt}</span><div className="feedback"><button className={feedback === 'useful' ? 'active' : ''} aria-label="Mark explanation useful" onClick={() => setFeedback('useful')}><ThumbsUp size={15}/></button><button className={feedback === 'not-useful' ? 'active' : ''} aria-label="Mark explanation not useful" onClick={() => setFeedback('not-useful')}><ThumbsDown size={15}/></button></div></div>
              </> : <p className="ai-unavailable">AI is unavailable. Deterministic status and evidence remain authoritative.</p>}
            </div> : <div className="no-ai"><CheckCircle2 size={18}/><span>No AI investigation needed for this integration.</span></div>}
          </aside>
        </section>
      </main>
    </div>
  )
}

export default App
