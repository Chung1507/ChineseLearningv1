export async function initializeGuestSession() {
  const response = await fetch('/api/v1/session', {
    credentials: 'same-origin',
  })

  if (!response.ok) {
    throw new Error(`Guest session initialization failed (${response.status})`)
  }
}
