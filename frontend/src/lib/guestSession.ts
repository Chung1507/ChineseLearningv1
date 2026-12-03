import { apiRequest } from './api'

type GuestSession = { csrfHeaderName: string; csrfToken: string }

let pending: Promise<GuestSession> | undefined

export function initializeGuestSession() {
  pending ??= apiRequest('/session')
    .then((response): Promise<GuestSession> => response.json())
    .finally(() => { pending = undefined })
  return pending
}
