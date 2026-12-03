import { apiRequest } from './api'

export async function initializeGuestSession() {
  await apiRequest('/session')
}
