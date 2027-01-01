import { request } from './http'
import type {
  AuthMe,
  CaseDetailResponse,
  DashboardResponse,
  EpisodeDetailResponse,
  EpisodeListItem,
  HandleCaseRequest,
  HandleCaseResponse,
  HealthInfo,
  PatientHistoryItem,
  PatientTaskView,
  PlanCreateRequest,
  PlanCreateResponse,
  ReviewAiRequest,
  ReviewAiResponse,
  SessionInfo,
  SubmitRequest,
  SubmitResponse
} from './types'

export function getHealth() {
  return request<HealthInfo>('/health', { authRedirect: false })
}

export function isDemoProfile(profile: string | null | undefined): boolean {
  return String(profile ?? '')
    .split(',')
    .map((value) => value.trim().toLowerCase())
    .includes('demo')
}

export function getMe() {
  return request<AuthMe>('/auth/me', { authRedirect: false })
}

export function getSession() {
  return request<SessionInfo>('/auth/session', { authRedirect: false })
}

export function loginStaff(username: string, password: string) {
  return request<AuthMe>('/auth/staff/login', {
    method: 'POST',
    body: { username, password },
    authRedirect: false
  })
}

export function loginPatient(username: string, password: string) {
  return request<AuthMe>('/auth/patient/login', {
    method: 'POST',
    body: { username, password },
    authRedirect: false
  })
}

export function logoutSession() {
  return request<null>('/auth/logout', { method: 'POST', authRedirect: false })
}

export function switchDemoRole(actorType: 'STAFF' | 'PATIENT', targetUsername: string) {
  return request<AuthMe>('/demo/switch-role', {
    method: 'POST',
    body: { actorType, targetUsername },
    authRedirect: false
  })
}

export function resetDemoData() {
  return request<{ reset: boolean; patients: number }>('/demo/reset', { method: 'POST' })
}

export function getDashboard() {
  return request<DashboardResponse>('/staff/dashboard')
}

export function listEpisodes(params: { keyword?: string; status?: string } = {}) {
  const query = new URLSearchParams()
  if (params.keyword?.trim()) {
    query.set('keyword', params.keyword.trim())
  }
  if (params.status?.trim()) {
    query.set('status', params.status.trim())
  }
  const suffix = query.toString() ? `?${query.toString()}` : ''
  return request<EpisodeListItem[]>(`/staff/episodes${suffix}`)
}

export function getEpisodeDetail(episodeId: number) {
  return request<EpisodeDetailResponse>(`/staff/episodes/${episodeId}`)
}

export function getCaseDetail(caseId: number) {
  return request<CaseDetailResponse>(`/staff/cases/${caseId}`)
}

export function handleCase(caseId: number, body: HandleCaseRequest) {
  return request<HandleCaseResponse>(`/staff/cases/${caseId}/handle`, { method: 'POST', body })
}

export function reviewAi(caseId: number, body: ReviewAiRequest) {
  return request<ReviewAiResponse>(`/staff/cases/${caseId}/review-ai`, { method: 'POST', body })
}

export function createPlan(body: PlanCreateRequest) {
  return request<PlanCreateResponse>('/staff/plans', { method: 'POST', body })
}

export function getPatientToday() {
  return request<PatientTaskView[]>('/patient/today')
}

export function getPatientHistory() {
  return request<PatientHistoryItem[]>('/patient/history')
}

export function submitTask(taskId: number, body: SubmitRequest) {
  return request<SubmitResponse>(`/patient/tasks/${taskId}/submit`, { method: 'POST', body })
}
