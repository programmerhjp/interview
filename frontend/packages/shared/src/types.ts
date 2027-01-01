export interface ApiEnvelope<T> {
  code: string
  message: string
  data: T
  requestId: string
  timestamp: string
}

export interface HealthInfo {
  status: string
  db: string
  profile: string
}

export interface AuthMe {
  actorType: string
  userId: number
  patientId: number | null
  username: string
  displayName: string
  role: string
  orgId: number
  demoEnabled: boolean
  roleSwitchEnabled: boolean
}

export interface SessionInfo {
  authenticated: boolean
  user: AuthMe | null
}

export interface FieldOption {
  label: string
  value: string
}

export interface FormField {
  key: string
  label: string
  type: string
  required?: boolean
  unit?: string
  min?: number
  max?: number
  options?: FieldOption[]
}

export interface FormSchema {
  title?: string
  nodeCode?: string
  taskType?: string
  offsetDays?: number
  allowFreeText?: boolean
  fields: FormField[]
}

export type Answers = Record<string, unknown>

export interface RuleHit {
  ruleCode: string
  severity: string
  reason: string
}

export interface AiEvidence {
  quote: string
  [key: string]: unknown
}

export interface AiResult {
  priority?: string | null
  needs_followup?: boolean
  summary?: string | null
  evidence?: AiEvidence[]
  suggested_action?: string | null
  [key: string]: unknown
}

export interface QuestionnaireSubmissionDetail {
  id: number
  answers: Answers
  freeText: string | null
  rulePriority: string
  ruleHits: RuleHit[]
  needsFollowup: boolean
  aiStatus: string
  submittedAt: string
}

export interface HandlingRecord {
  id: number
  action: string
  resultNote: string
  nextFollowUpAt: string | null
  createdBy: number
  createdAt: string
}

export interface FollowupCaseInfo {
  id: number
  episodeId?: number
  patientId?: number
  sourceTaskId?: number | null
  sourceSubmissionId?: number | null
  triggerSource: string
  title: string
  priority: string
  status: string
  assigneeId?: number
  aiReviewStatus: string
  aiRejectReason?: string | null
  aiResult?: AiResult | null
  nextFollowUpAt?: string | null
  openedAt: string
  closedAt?: string | null
  handlingRecords?: HandlingRecord[]
}

export interface PatientInfo {
  id: number
  patientNo: string
  name: string
  gender?: string
  birthDate?: string
  phoneMasked: string
}

export interface EpisodeInfo {
  id: number
  deptId?: number
  deptName: string
  episodeNo?: string
  diagnosisTag: string | null
  dischargeDate: string
  primaryNurseId?: number
  status: string
}

export interface FollowupTaskDetail {
  id: number
  planId: number
  nodeCode: string
  taskType: string
  title: string
  formSchema: FormSchema | null
  dueAt: string
  status: string
  completedAt: string | null
  submission: QuestionnaireSubmissionDetail | null
}

export interface PatientObservation {
  id: number
  metricCode: string
  valueNum: number
  unit: string
  measuredAt: string
}

export interface FollowupPlan {
  id: number
  name: string
  templateVersion: number
  startDate: string
  endDate: string
  status: string
}

export interface CaseDetailResponse {
  case: FollowupCaseInfo
  patient: PatientInfo | null
  episode: EpisodeInfo
  task: FollowupTaskDetail | null
  submission: QuestionnaireSubmissionDetail | null
  handlingRecords: HandlingRecord[]
}

export interface EpisodeDetailResponse {
  patient: PatientInfo
  episode: EpisodeInfo
  plans: FollowupPlan[]
  tasks: FollowupTaskDetail[]
  observations: PatientObservation[]
  cases: FollowupCaseInfo[]
}

export interface CaseQueueItem {
  caseId: number
  episodeId: number
  patientId: number
  patientName: string
  patientNo: string
  title: string
  priority: string
  triggerSource: string
  status: string
  aiReviewStatus: string
  aiStatus: string | null
  openedAt: string
}

export interface DashboardResponse {
  todayDueCount: number
  todayCompletedCount: number
  overdueCount: number
  pendingCaseCount: number
  priorityQueue: CaseQueueItem[]
}

export interface EpisodeListItem {
  episodeId: number
  patientId: number
  patientNo: string
  patientName: string
  phoneMasked: string
  deptName: string
  diagnosisTag: string | null
  dischargeDate: string
  status: string
  primaryNurseId: number
  activePlanCount: number
  pendingTaskCount: number
  openCaseCount: number
}

export interface PatientTaskView {
  id: number
  planId: number
  episodeId: number
  nodeCode: string
  taskType: string
  title: string
  formSchema: FormSchema
  dueAt: string
  status: string
  completedAt: string | null
}

export interface PatientHistoryItem {
  submissionId: number
  taskId: number
  taskTitle: string
  taskType: string
  formSchema: FormSchema
  submittedAt: string
  answers: Answers
  freeText: string | null
  rulePriority: string
  needsFollowup: boolean
  aiStatus: string
}

export interface SubmitResponse {
  submissionId: number
  taskId: number
  taskStatus: string
  rulePriority: string
  needsFollowup: boolean
  caseId: number | null
  aiStatus: string
  replayed: boolean
}

export interface TaskBrief {
  id: number
  nodeCode: string
  title: string
  dueAt: string
  status: string
}

export interface PlanCreateResponse {
  planId: number
  episodeId: number
  planName: string
  startDate: string
  endDate: string
  tasks: TaskBrief[]
}

export interface PlanCreateRequest {
  episodeId: number
  templateCode: string
  startDate: string
}

export interface SubmitRequest {
  idempotencyKey: string
  answers: Answers
  freeText?: string | null
}

export interface HandleCaseRequest {
  action: string
  resultNote: string
  nextFollowUpAt?: string | null
}

export interface HandleCaseResponse {
  caseId: number
  status: string
  handlingRecordId: number
  nextFollowUpAt: string | null
}

export interface ReviewAiRequest {
  decision: 'CONFIRMED' | 'REJECTED'
  rejectReason?: string | null
}

export interface ReviewAiResponse {
  caseId: number
  aiReviewStatus: string
  caseStatus: string
}
