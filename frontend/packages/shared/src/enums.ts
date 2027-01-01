export type TagTone = 'primary' | 'success' | 'warning' | 'danger' | 'info'

const LABELS = {
  priority: {
    HIGH: '高危',
    MEDIUM: '中危',
    LOW: '低危'
  },
  triggerSource: {
    RULE: '规则红线',
    OVERDUE: '任务逾期',
    AI: 'AI 建议'
  },
  caseStatus: {
    OPEN: '待处理',
    IN_PROGRESS: '跟进中',
    RESOLVED: '已关闭'
  },
  taskStatus: {
    PENDING: '待完成',
    OVERDUE: '已逾期',
    COMPLETED: '已完成',
    CANCELLED: '已取消'
  },
  aiReviewStatus: {
    NONE: '无',
    PENDING: '待人工确认',
    CONFIRMED: '已确认',
    REJECTED: '已驳回'
  },
  aiStatus: {
    SKIPPED: '未触发',
    PENDING: 'AI 整理中',
    DONE: '已完成',
    FAILED: 'AI 暂不可用'
  },
  handlingAction: {
    CONTACTED: '已联系',
    NO_ANSWER: '未接通',
    RESCHEDULED: '已改期',
    CLOSED: '已关闭'
  },
  suggestedAction: {
    PHONE_VERIFY: '建议电话核实',
    OBSERVE: '继续观察',
    ESCALATE_TO_DOCTOR: '建议转交医生'
  },
  aiRejectReason: {
    FALSE_POSITIVE: '误报风险',
    MISSED_SYMPTOM: '漏提关键症状',
    INACCURATE_SUMMARY: '摘要失真',
    IRRELEVANT_EVIDENCE: '证据不相关'
  },
  episodeStatus: {
    ACTIVE: '随访中',
    COMPLETED: '已结案',
    READMITTED: '再入院'
  },
  planStatus: {
    ACTIVE: '进行中',
    COMPLETED: '已完成',
    CANCELLED: '已取消'
  },
  taskType: {
    QUESTIONNAIRE: '问卷',
    CHECKIN: '体征打卡'
  },
  metric: {
    TEMP: '体温',
    BP_SYS: '收缩压',
    BP_DIA: '舒张压',
    WEIGHT: '体重',
    PAIN_SCORE: '疼痛评分'
  },
  gender: {
    MALE: '男',
    FEMALE: '女',
    UNKNOWN: '未知'
  }
} satisfies Record<string, Record<string, string>>

export type EnumKind = keyof typeof LABELS

const TONES: Partial<Record<EnumKind, Record<string, TagTone>>> = {
  priority: { HIGH: 'danger', MEDIUM: 'warning', LOW: 'info' },
  triggerSource: { RULE: 'danger', OVERDUE: 'warning', AI: 'primary' },
  caseStatus: { OPEN: 'danger', IN_PROGRESS: 'primary', RESOLVED: 'success' },
  taskStatus: { PENDING: 'primary', OVERDUE: 'danger', COMPLETED: 'success', CANCELLED: 'info' },
  aiReviewStatus: { NONE: 'info', PENDING: 'warning', CONFIRMED: 'success', REJECTED: 'danger' },
  aiStatus: { SKIPPED: 'info', PENDING: 'primary', DONE: 'success', FAILED: 'warning' },
  handlingAction: { CONTACTED: 'primary', NO_ANSWER: 'warning', RESCHEDULED: 'primary', CLOSED: 'success' },
  suggestedAction: { PHONE_VERIFY: 'warning', OBSERVE: 'primary', ESCALATE_TO_DOCTOR: 'danger' },
  episodeStatus: { ACTIVE: 'primary', COMPLETED: 'success', READMITTED: 'warning' },
  planStatus: { ACTIVE: 'primary', COMPLETED: 'success', CANCELLED: 'info' },
  taskType: { QUESTIONNAIRE: 'primary', CHECKIN: 'success' }
}

export function normalizeCode(value: unknown): string {
  return typeof value === 'string' ? value.trim().toUpperCase() : ''
}

export function labelFor(kind: EnumKind, value: unknown, fallback = '-'): string {
  const code = normalizeCode(value)
  const label = (LABELS[kind] as Record<string, string>)[code]
  if (label) {
    return label
  }
  return typeof value === 'string' && value.trim() ? value.trim() : fallback
}

export function toneFor(kind: EnumKind, value: unknown, fallback: TagTone = 'info'): TagTone {
  const code = normalizeCode(value)
  return TONES[kind]?.[code] ?? fallback
}

export function aiWorkbenchState(
  aiStatus: unknown,
  aiReviewStatus: unknown
): { label: string; tone: TagTone } {
  const review = normalizeCode(aiReviewStatus)
  const status = normalizeCode(aiStatus)

  if (review === 'PENDING') {
    return { label: '待人工确认', tone: 'warning' }
  }
  if (review === 'CONFIRMED') {
    return { label: '已确认', tone: 'success' }
  }
  if (review === 'REJECTED') {
    return { label: '已驳回', tone: 'danger' }
  }
  if (status === 'PENDING') {
    return { label: 'AI 整理中…', tone: 'primary' }
  }
  if (status === 'FAILED') {
    return { label: 'AI 暂不可用', tone: 'warning' }
  }
  if (status === 'DONE') {
    return { label: 'AI 已完成', tone: 'success' }
  }
  return { label: '-', tone: 'info' }
}
