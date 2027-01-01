import type { ApiEnvelope } from './types'

export const API_BASE = '/api/v1'

export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly requestId: string

  constructor(status: number, code: string, message: string, requestId = '') {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.requestId = requestId
  }
}

interface ApiConfig {
  loginPath: string
}

const config: ApiConfig = { loginPath: '/login' }

export function configureApi(options: Partial<ApiConfig>) {
  if (options.loginPath) {
    config.loginPath = options.loginPath
  }
}

export interface RequestOptions {
  method?: string
  body?: unknown
  authRedirect?: boolean
  signal?: AbortSignal
}

export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  let response: Response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method: options.method ?? 'GET',
      credentials: 'same-origin',
      headers: {
        'Content-Type': 'application/json'
      },
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      signal: options.signal
    })
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw error
    }
    throw new ApiError(0, 'NETWORK_ERROR', '网络异常，请稍后重试')
  }

  let payload: ApiEnvelope<T> | null = null
  try {
    payload = (await response.json()) as ApiEnvelope<T>
  } catch {
    payload = null
  }

  if (response.status === 401) {
    if (options.authRedirect !== false && window.location.pathname !== config.loginPath) {
      window.location.assign(config.loginPath)
    }
    throw new ApiError(
      response.status,
      payload?.code ?? 'UNAUTHORIZED',
      payload?.message ?? '未登录或会话已过期',
      payload?.requestId
    )
  }

  if (!payload) {
    throw new ApiError(response.status, 'INVALID_RESPONSE', `请求失败（HTTP ${response.status}）`)
  }

  if (response.status !== 200 || payload.code !== 'OK') {
    throw new ApiError(
      response.status,
      payload.code || 'REQUEST_FAILED',
      payload.message || '请求失败，请稍后重试',
      payload.requestId
    )
  }

  return payload.data
}

export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    return error.requestId ? `${error.message}（请求号：${error.requestId}）` : error.message
  }
  if (error instanceof Error) {
    return error.message
  }
  return '请求失败，请稍后重试'
}
