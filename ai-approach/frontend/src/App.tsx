import { useDeferredValue, useEffect, useMemo, useState, type FormEvent } from 'react'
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
import {
  ApiError,
  explainIntegration,
  getIntegration,
  listIntegrations,
  submitExplanationFeedback,
  type HealthStatus,
  type Integration,
} from './api'
import './App.css'

const statusMeta: Record<HealthStatus, { label: string; icon: typeof CheckCircle2 }> = {
  healthy: { label: 'Healthy', icon: CheckCircle2 },
  degraded: { label: 'Degraded', icon: AlertTriangle },
  unhealthy: { label: 'Unhealthy', icon: XCircle },
  unknown: { label: 'Unknown', icon: Clock3 },
}

const windowApiValue: Record<string, string> = {
  '15 minutes': '15m',
  '1 hour': '1h',
  '24 hours': '24h',
  '7 days': '7d',
}

function formatInstant(value: string | null) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '—'
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date)
}

function App() {
  const [statusFilter, setStatusFilter] = useState<'all' | HealthStatus>('all')
  const [providerFilter, setProviderFilter] = useState('all')
  const [search, setSearch] = useState('')
  const deferredSearch = useDeferredValue(search)
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [window, setWindow] = useState('1 hour')
  const [integrations, setIntegrations] = useState<Integration[]>([])
  const [selected, setSelected] = useState<Integration | null>(null)
  const [feedback, setFeedback] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [actionLoading, setActionLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [authOpen, setAuthOpen] = useState(false)
  const [tokenDraft, setTokenDraft] = useState(() => sessionStorage.getItem('api-health-bearer-token') ?? '')

  const apiWindow = windowApiValue[window] ?? '1h'

  useEffect(() => {
    let cancelled = false

    async function load() {
      setLoading(true)
      setError(null)
      try {
        const page = await listIntegrations({
          status: statusFilter,
          provider: providerFilter,
          search: deferredSearch,
          window: apiWindow,
        })
        if (cancelled) return
        setIntegrations(page.content)
        setSelectedId((current) => current && page.content.some((item) => item.id === current)
          ? current
          : page.content[0]?.id ?? null)
      } catch (caught) {
        if (cancelled) return
        if (caught instanceof ApiError && (caught.status === 401 || caught.status === 403)) {
          setAuthOpen(true)
        }
        setError(caught instanceof Error ? caught.message : 'Unable to load integrations')
      } finally {
        if (!cancelled) setLoading(false)
      }
    }

    void load()
    return () => { cancelled = true }
  }, [statusFilter, providerFilter, deferredSearch, apiWindow])

  useEffect(() => {
    if (!selectedId) {
      setSelected(null)
      return
    }

    let cancelled = false
    async function loadSelected() {
      try {
        const detail = await getIntegration(selectedId as string, apiWindow)
        if (!cancelled) setSelected(detail)
      } catch (caught) {
        if (!cancelled) setError(caught instanceof Error ? caught.message : 'Unable to load integration')
      }
    }
    void loadSelected()
    return () => { cancelled = true }
  }, [selectedId, apiWindow])

  const providers = useMemo(
    () => [...new Set(integrations.map((item) => item.provider))].sort(),
    [integrations],
  )

  const summaryCounts = useMemo(() => {
    const counts: Record<HealthStatus, number> = {
      healthy: 0,
      degraded: 0,
      unhealthy: 0,
      unknown: 0,
    }
    for (const item of integrations) counts[item.status]++
    return counts
  }, [integrations])

  async function refresh() {
    setLoading(true)
    setError(null)
    try {
      const page = await listIntegrations({
        status: statusFilter,
        provider: providerFilter,
        search: deferredSearch,
        window: apiWindow,
      })
      setIntegrations(page.content)
      if (!page.content.some((item) => item.id === selectedId)) {
        setSelectedId(page.content[0]?.id ?? null)
      }
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : 'Unable to refresh integrations')
    } finally {
      setLoading(false)
    }
  }

  function saveToken(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (tokenDraft.trim()) {
      sessionStorage.setItem('api-health-bearer-token', tokenDraft.trim())
    } else {
      sessionStorage.removeItem('api-health-bearer-token')
    }
    setAuthOpen(false)
    void refresh()
  }

  async function pollIntegration(id: string, version: number) {
    for (let attempt = 0; attempt < 20; attempt++) {
      const detail = await getIntegration(id, apiWindow)
      if (detail.version >= version) {
        setSelected(detail)
        return detail
      }
      await new Promise((resolve) => setTimeout(resolve, 500))
    }
    return await getIntegration(id, apiWindow)
  }

  async function requestExplanation() {
    if (!selected) return
    setActionLoading(true)
    setError(null)
    try {
      const result = await explainIntegration(selected.id, selected.version)
      if ('tenant' in result) {
        setSelected(result)
      } else {
        await pollIntegration(selected.id, result.version)
      }
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : 'Unable to request explanation')
    } finally {
      setActionLoading(false)
    }
  }

  async function recordFeedback(value: 'useful' | 'not-useful') {
    if (!selected) return
    setActionLoading(true)
    setError(null)
    try {
      const result = await submitExplanationFeedback(selected.id, selected.version, value)
      setFeedback(value)
      await pollIntegration(selected.id, result.version)
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : 'Unable to record feedback')
    } finally {
      setActionLoading(false)
    }
  }

  return (
    <div className="app-shell">
      <aside className="sidebar" aria-label="Primary navigation">
        <div className="brand"><div className="brand-mark"><Activity size={19} /></div><span>PulseOps</span></div>
        <nav>
          <button className="nav-item active"><Activity size={18} /> Integrations</button>
          <button className="nav-item"><AlertTriangle size={18} /> Alerts</button>
          <button className="nav-item"><ServerCrash size={18} /> Event logs</button>
        </nav>
        <div className="environment"><span>Environment</span><strong>Production</strong></div>
      </aside>

      <main>
        <header className="topbar">
          <div><p className="eyebrow">Operations dashboard</p><h1>Integration health</h1></div>
          <div className="topbar-actions">
            <button className="icon-button" aria-label="Refresh data" onClick={() => void refresh()} disabled={loading}>
              <RefreshCw size={18} className={loading ? 'spinning' : ''} />
            </button>
            <button className="avatar" aria-label="Configure API authentication" onClick={() => setAuthOpen(true)}>API</button>
          </div>
        </header>

        {error && <div className="api-error" role="alert"><span>{error}</span><button onClick={() => setError(null)}>Dismiss</button></div>}

        <section className="summary-grid" aria-label="Health summary">
          {(['unhealthy', 'degraded', 'healthy', 'unknown'] as HealthStatus[]).map((status) => {
            const count = summaryCounts[status]
            const Icon = statusMeta[status].icon
            return (
              <button key={status} className={`summary-card ${status}`} onClick={() => setStatusFilter(status)}>
                <div className="summary-icon"><Icon size={18} /></div>
                <div><strong>{count}</strong><span>{statusMeta[status].label}</span></div>
              </button>
            )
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
          <label><select value={window} onChange={(event) => setWindow(event.target.value)}>
            <option>15 minutes</option><option>1 hour</option><option>24 hours</option><option>7 days</option>
          </select></label>
        </section>

        <section className="content-grid">
          <div className="integration-list">
            <div className="section-heading"><div><h2>Integrations</h2><p>{loading ? 'Loading…' : `${integrations.length} integrations`}</p></div></div>
            <div className="table-header"><span>Integration</span><span>Status</span><span>Error rate</span><span>p95</span><span /></div>
            {integrations.map((item) => {
              const Icon = statusMeta[item.status].icon
              return (
                <button key={item.id} className={`integration-row ${selectedId === item.id ? 'selected' : ''}`} onClick={() => { setSelectedId(item.id); setFeedback(null) }}>
                  <div className="integration-name"><span className="provider-icon">{item.provider.charAt(0)}</span><div><strong>{item.tenant}</strong><span>{item.provider} · {item.operation}</span></div></div>
                  <div className={`status-badge ${item.status}`}><Icon size={15} />{statusMeta[item.status].label}</div>
                  <strong className="metric-value">{item.errorRate.toFixed(1)}%</strong>
                  <strong className="metric-value">{item.p95Latency ? `${item.p95Latency} ms` : '—'}</strong>
                  <ChevronRight size={17} className="row-arrow" />
                </button>
              )
            })}
            {!loading && integrations.length === 0 && <div className="empty-state">No integrations match these filters.</div>}
          </div>

          {selected && (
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
                  <div><span>Last success</span><strong>{formatInstant(selected.lastSuccess)}</strong></div>
                  <div><span>Telemetry</span><strong>{formatInstant(selected.telemetryReceived)}</strong></div>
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

              {selected.status !== 'healthy' && selected.status !== 'unknown' ? (
                <div className="ai-panel">
                  <div className="ai-heading"><div className="ai-icon"><Sparkles size={17}/></div><div><p>AI advisory</p><h3>{selected.explanation ? 'Investigation guidance' : 'Explanation unavailable'}</h3></div></div>
                  {selected.explanation ? (
                    <>
                      <p className="advisory-label">Advisory hypothesis — not a confirmed diagnosis</p>
                      <p className="ai-summary">{selected.explanation.summary}</p>
                      <div className="ai-columns">
                        <div><h4>Likely causes</h4><ul>{selected.explanation.likelyCauses.map((cause) => <li key={cause}>{cause}</li>)}</ul></div>
                        <div><h4>Suggested checks</h4><ul>{selected.explanation.suggestedChecks.map((check) => <li key={check}>{check}</li>)}</ul></div>
                      </div>
                      <div className="ai-footer"><span>{selected.explanation.generatedAt ? `Generated ${formatInstant(selected.explanation.generatedAt)}` : 'Generated by the configured advisory provider'}</span><div className="feedback"><button disabled={actionLoading} className={feedback === 'useful' ? 'active' : ''} aria-label="Mark explanation useful" onClick={() => void recordFeedback('useful')}><ThumbsUp size={15}/></button><button disabled={actionLoading} className={feedback === 'not-useful' ? 'active' : ''} aria-label="Mark explanation not useful" onClick={() => void recordFeedback('not-useful')}><ThumbsDown size={15}/></button></div></div>
                    </>
                  ) : (
                    <>
                      <p className="ai-unavailable">AI is unavailable. Deterministic status and evidence remain authoritative.</p>
                      {selected.allowedActions.includes('explanation') && <button className="action-button" disabled={actionLoading} onClick={() => void requestExplanation()}>{actionLoading ? 'Requesting…' : 'Request explanation'}</button>}
                    </>
                  )}
                </div>
              ) : (
                <div className="no-ai"><CheckCircle2 size={18}/><span>No AI investigation needed for this integration.</span></div>
              )}
            </aside>
          )}
        </section>
      </main>

      {authOpen && (
        <div className="auth-overlay" role="dialog" aria-modal="true" aria-labelledby="auth-title">
          <form className="auth-dialog" onSubmit={saveToken}>
            <h2 id="auth-title">API bearer token</h2>
            <p>Paste a Keycloak access token with a health-viewer or health-editor role.</p>
            <input type="password" value={tokenDraft} onChange={(event) => setTokenDraft(event.target.value)} placeholder="Bearer token" autoComplete="off" />
            <div className="auth-actions"><button type="button" onClick={() => setAuthOpen(false)}>Cancel</button><button type="submit">Connect</button></div>
          </form>
        </div>
      )}
    </div>
  )
}

export default App

