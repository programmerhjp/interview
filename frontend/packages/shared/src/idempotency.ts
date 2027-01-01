function secureRandomToken(): string {
  const cryptoApi = globalThis.crypto
  if (!cryptoApi) {
    return ''
  }

  try {
    if (typeof cryptoApi.randomUUID === 'function') {
      const token = cryptoApi.randomUUID().replace(/-/g, '').slice(0, 16)
      if (token) {
        return token
      }
    }
  } catch {
    // randomUUID is unavailable outside a secure context in some browsers.
  }

  try {
    if (typeof cryptoApi.getRandomValues === 'function') {
      const bytes = new Uint8Array(8)
      cryptoApi.getRandomValues(bytes)
      return Array.from(bytes, (value) => value.toString(16).padStart(2, '0')).join('')
    }
  } catch {
    // Fall through to the timestamp fallback below.
  }

  return ''
}

export function newIdempotencyKey(taskId: number | string): string {
  let token = secureRandomToken()
  if (!token) {
    token = `${Date.now().toString(16)}${Math.random().toString(16).slice(2, 10)}`
  }
  return `sub_${taskId}_${token}`.slice(0, 64)
}
