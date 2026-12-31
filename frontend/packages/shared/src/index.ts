export const API_BASE = '/api/v1'

export type ApiResponse<T> = {
  code: string
  message: string
  data: T
  requestId: string
  timestamp: string
}
