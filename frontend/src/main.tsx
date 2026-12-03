import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './app/App.tsx'
import { initializeGuestSession } from './lib/guestSession.ts'

void initializeGuestSession().catch(() => {
  console.error('Không thể khởi tạo phiên khách.')
})

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)

