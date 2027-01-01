import type { AiResult, Answers, FormField, FormSchema } from './types'

export interface AnswerItem {
  key: string
  label: string
  value: string
}

function optionLabel(field: FormField | undefined, value: string): string {
  const option = field?.options?.find((item) => String(item.value) === value)
  return option?.label ?? value
}

export function formatAnswerValue(field: FormField | undefined, value: unknown): string {
  if (value === null || value === undefined || value === '') {
    return '-'
  }

  if (Array.isArray(value)) {
    if (value.length === 0) {
      return '-'
    }
    return value.map((item) => optionLabel(field, String(item))).join('、')
  }

  if (typeof value === 'boolean') {
    return value ? '是' : '否'
  }

  if (field?.type === 'single_select') {
    return optionLabel(field, String(value))
  }

  if (field?.type === 'number' || typeof value === 'number') {
    return field?.unit ? `${String(value)} ${field.unit}` : String(value)
  }

  if (typeof value === 'object') {
    return JSON.stringify(value)
  }

  return String(value)
}

export function buildAnswerItems(
  schema: FormSchema | null | undefined,
  answers: Answers | null | undefined
): AnswerItem[] {
  if (!answers || typeof answers !== 'object') {
    return []
  }

  const fields = schema?.fields ?? []
  const knownKeys = new Set(fields.map((field) => field.key))
  const items: AnswerItem[] = []

  for (const field of fields) {
    if (Object.prototype.hasOwnProperty.call(answers, field.key)) {
      items.push({
        key: field.key,
        label: field.label || field.key,
        value: formatAnswerValue(field, answers[field.key])
      })
    }
  }

  for (const key of Object.keys(answers)) {
    if (!knownKeys.has(key)) {
      items.push({
        key,
        label: key,
        value: formatAnswerValue(undefined, answers[key])
      })
    }
  }

  return items
}

export function formatAnswerSummary(
  schema: FormSchema | null | undefined,
  answers: Answers | null | undefined,
  separator = '；'
): string {
  const items = buildAnswerItems(schema, answers)
  return items.length ? items.map((item) => `${item.label}：${item.value}`).join(separator) : '-'
}

export function evidenceQuotes(aiResult: AiResult | null | undefined): string[] {
  if (!aiResult || !Array.isArray(aiResult.evidence)) {
    return []
  }
  return aiResult.evidence
    .map((item) => (typeof item?.quote === 'string' ? item.quote.trim() : ''))
    .filter(Boolean)
}

export interface HighlightSegment {
  text: string
  highlighted: boolean
}

export function splitHighlightedText(text: string | null | undefined, quotes: string[] = []): HighlightSegment[] {
  if (!text) {
    return []
  }

  const ranges: Array<{ start: number; end: number }> = []
  for (const rawQuote of quotes) {
    const quote = rawQuote.trim()
    if (!quote) {
      continue
    }
    let start = text.indexOf(quote)
    while (start !== -1) {
      ranges.push({ start, end: start + quote.length })
      start = text.indexOf(quote, start + quote.length)
    }
  }

  if (ranges.length === 0) {
    return [{ text, highlighted: false }]
  }

  ranges.sort((left, right) => left.start - right.start)
  const merged: Array<{ start: number; end: number }> = []
  for (const range of ranges) {
    const previous = merged[merged.length - 1]
    if (previous && range.start <= previous.end) {
      previous.end = Math.max(previous.end, range.end)
    } else {
      merged.push({ ...range })
    }
  }

  const segments: HighlightSegment[] = []
  let cursor = 0
  for (const range of merged) {
    if (range.start > cursor) {
      segments.push({ text: text.slice(cursor, range.start), highlighted: false })
    }
    segments.push({ text: text.slice(range.start, range.end), highlighted: true })
    cursor = range.end
  }
  if (cursor < text.length) {
    segments.push({ text: text.slice(cursor), highlighted: false })
  }
  return segments
}
