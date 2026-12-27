import { queryOptions } from '@tanstack/react-query'
import { apiRequest } from './api'
import { initializeGuestSession } from './guestSession'

export type Policy = {
  activeAttemptLimit: number; maxQuestions: number; maxTestMinutes: number; testAudioPlays: number
  guestDays: number; inactiveDays: number; completedDays: number; cancelledDays: number
}
export type Settings = { revision: number; policy: Policy }
export type ManagedUser = {
  id: string; email: string | null; displayName: string | null; role: 'ADMIN' | 'USER'
  status: 'ACTIVE' | 'LOCKED'; createdAt: string
}
export type UserAction = 'LOCK' | 'UNLOCK' | 'REVOKE'
export type Audit = { id: number; action: string; createdAt: string; metadata: string }

export async function readSystem<T>(path: string, signal?: AbortSignal): Promise<T> {
  return (await apiRequest(path, signal)).json()
}

export async function writeSystem<T>(path: string, method: 'POST' | 'PUT' | 'DELETE', value?: unknown): Promise<T> {
  const session = await initializeGuestSession()
  const response = await apiRequest(path, undefined, { method, headers: {
    [session.csrfHeaderName]: session.csrfToken, 'Content-Type': 'application/json',
  }, body: value === undefined ? undefined : JSON.stringify(value) })
  return response.status === 204 ? undefined as T : response.json()
}

export const settingsQuery = queryOptions({
  queryKey: ['system-policy'], queryFn: ({ signal }) => readSystem<Settings>('/settings', signal), staleTime: 0,
})
