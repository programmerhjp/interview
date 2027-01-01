import { reactive } from 'vue'
import {
  ApiError,
  getSession,
  loginPatient as apiLoginPatient,
  logoutSession,
  switchDemoRole,
  type AuthMe
} from '@followup/shared'

export const patientSession = reactive<{ me: AuthMe | null }>({
  me: null
})

export async function loadPatientSession(): Promise<AuthMe | null> {
  try {
    const current = await getSession()
    patientSession.me = current.authenticated ? current.user : null
    return patientSession.me
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      patientSession.me = null
      return null
    }
    throw error
  }
}

export async function loginPatient(username: string, password: string): Promise<AuthMe> {
  const me = await apiLoginPatient(username, password)
  patientSession.me = me
  return me
}

export async function loginDemoPatient(): Promise<AuthMe> {
  const me = await switchDemoRole('PATIENT', 'patient01')
  patientSession.me = me
  return me
}

export async function logoutPatient(): Promise<void> {
  try {
    await logoutSession()
  } finally {
    patientSession.me = null
  }
}
