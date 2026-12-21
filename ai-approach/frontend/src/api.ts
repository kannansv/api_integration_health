export type HealthStatus = 'healthy' | 'degraded' | 'unhealthy' | 'unknown'

export interface TrendPoint {
  time: string
  errors: number
  latency: number
}

export interface IntegrationExplanation {
  summary: string
  likelyCauses: string[]
  suggestedChecks: string[]
  evidenceReferences: string[]
  generatedAt: string | null
  model: string | null
  feedback: string | null
}

export interface Integration {
  id: string
  window: string
  version: number
  tenant: string
  provider: string
  operation: string
  status: HealthStatus
  reason: string
  reasonCodes: string[]
  errorRate: number
  requestVolume: number
  p95Latency: number
  lastSuccess: string | null
  lastEvent: string | null
  telemetryReceived: string | null
  trend: TrendPoint[]
  explanation: IntegrationExplanation | null
  activeAlert: boolean
  allowedActions: string[]
}

export interface PagedResponse<T> {
  content: T[]
  totalElements: number
  totalPages: number
  page: number
  size: number
}

export interface CommandResult {
  id: string
  version: number
}

export interface ProblemDetails {
  title?: string
  detail?: string
  status?: number
}

export class ApiError extends Error {
  status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

function apiBaseUrl() {
  return (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? '/api'
}

function getToken() {
  return sessionStorage.getItem('api-health-bearer-token') ?? (import.meta.env.VITE_API_TOKEN as string | undefined) ?? ''
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const token = getToken()
  const headers = new Headers(init.headers)
  headers.set('Accept', 'application/json')
  if (init.body) headers.set('Content-Type', 'application/json')
  if (token) headers.set('Authorization', `Bearer ${token}`)

  const response = await fetch(`${apiBaseUrl()}${path}`, { ...init, headers })
  if (!response.ok) {
    let message = `Request failed with status ${response.status}`
    try {
      const problem = await response.json() as ProblemDetails
      message = problem.detail || problem.title || message
    } catch {
      // Keep the status-based fallback for non-JSON responses.
    }
    throw new ApiError(response.status, message)
  }
  if (response.status === 204) return undefined as T
  return await response.json() as T
}

export async function listIntegrations(params: {
  status: 'all' | HealthStatus
  provider: string
  search: string
  window: string
}): Promise<PagedResponse<Integration>> {
  const query = new URLSearchParams({
    window: params.window,
    page: '0',
    size: '100',
  })
  if (params.status !== 'all') query.set('status', params.status)
  if (params.provider !== 'all') query.set('provider', params.provider)
  if (params.search.trim()) query.set('q', params.search.trim())

  const result = await request<Record<string, unknown>>(`/health-integrations?${query}`)
  const embedded = result._embedded as Record<string, Integration[] | undefined> | undefined
  const content = embedded
    ? Object.values(embedded).find((value): value is Integration[] => Array.isArray(value)) ?? []
    : []
  const page = result.page as { number: number; size: number; totalElements: number; totalPages: number } | undefined
  return {
    content,
    totalElements: page?.totalElements ?? content.length,
    totalPages: page?.totalPages ?? 1,
    page: page?.number ?? 0,
    size: page?.size ?? content.length,
  }
}

export async function getIntegration(id: string, window: string): Promise<Integration> {
  return await request<Integration>(`/health-integrations/${encodeURIComponent(id)}?window=${encodeURIComponent(window)}`)
}

export async function explainIntegration(id: string, version: number): Promise<Integration | CommandResult> {
  return await request<Integration | CommandResult>(`/health-integrations/${encodeURIComponent(id)}/explanation`, {
    method: 'POST',
    body: JSON.stringify({ version }),
  })
}

export async function submitExplanationFeedback(id: string, version: number, feedback: 'useful' | 'not-useful'): Promise<CommandResult> {
  return await request<CommandResult>(`/health-integrations/${encodeURIComponent(id)}/feedback`, {
    method: 'POST',
    body: JSON.stringify({ version, feedback }),
  })
}
