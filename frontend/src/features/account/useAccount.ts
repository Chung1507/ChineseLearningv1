import { useQuery } from '@tanstack/react-query'
import { apiRequest } from '../../lib/api'

type Profile = { displayName: string | null; email: string | null; role: 'USER' | 'ADMIN' }
type AccountSession = { googleEnabled: boolean; user: Profile | null; deletionVerified: boolean }

export function useAccount() {
  return useQuery({
    queryKey: ['account'],
    queryFn: async ({ signal }): Promise<AccountSession> => (await apiRequest('/me', signal)).json(),
    staleTime: 0,
  })
}
