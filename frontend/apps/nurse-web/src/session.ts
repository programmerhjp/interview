import { reactive } from 'vue'
import {
  ApiError,
  getHealth,
  getSession,
  isDemoProfile,
  loginStaff as apiLoginStaff,
  logoutSession,
  resetDemoData,
  switchDemoRole,
  type AuthMe,
  type HealthInfo
} from '@followup/shared'

export const session = reactive<{
  me: AuthMe | null
  health: HealthInfo | null
}>({
  me: null,
  health: null
})

export async function loadSession(): Promise<AuthMe | null> {
  try {
    const current = await getSession()
    session.me = current.authenticated ? current.user : null
    return session.me
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      session.me = null
      return null
    }
    throw error
  }
}

export async function loadHealth(): Promise<HealthInfo> {
  const health = await getHealth()
  session.health = health
  return health
}

export function demoProfileActive(): boolean {
  return isDemoProfile(session.health?.profile)
}

export async function loginStaff(username: string, password: string): Promise<AuthMe> {
  const me = await apiLoginStaff(username, password)
  session.me = me
  return me
}

export async function switchStaffRole(username: string): Promise<AuthMe> {
  const me = await switchDemoRole('STAFF', username)
  session.me = me
  return me
}

export async function logoutStaff(): Promise<void> {
  try {
    await logoutSession()
  } finally {
    session.me = null
  }
}

export async function resetDemo(): Promise<void> {
  await resetDemoData()
}
