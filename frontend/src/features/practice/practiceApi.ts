import { queryOptions } from '@tanstack/react-query'
import { apiRequest } from '../../lib/api'
import { initializeGuestSession } from '../../lib/guestSession'

export type Answer = { text: string } | { optionId: string }
export type Feedback = {
  gradingStatus: 'CORRECT' | 'INCORRECT' | 'PARTIALLY_CORRECT' | 'UNANSWERED'
  earnedScore: number
  maxScore: number
  correctAnswer: Answer
  explanation?: string
}
export type PracticeQuestion = {
  questionId: string
  position: number
  content: {
    type: 'SINGLE_CHOICE' | 'HANZI_INPUT' | 'PINYIN_INPUT'
    text: string
    options: { id: string; text: string }[]
  }
  status: 'UNANSWERED' | 'DRAFT' | 'CONFIRMED'
  answer?: Answer
  revision: number
  feedback?: Feedback
}
export type Summary = {
  earnedScore: number
  maxScore: number
  scorePercentage: number
  unanswered: number
}
export type Attempt = {
  attemptId: string
  status: 'IN_PROGRESS' | 'SUBMITTED' | 'CANCELLED' | 'EXPIRED'
  currentPosition: number
  levelNames: string[]
  questions: PracticeQuestion[]
  summary: Summary | null
}

export const activePracticeKey = ['practice', 'active'] as const
export const practiceKey = (id: string) => ['practice', 'detail', id] as const

export const activePracticeQuery = queryOptions({
  queryKey: activePracticeKey,
  queryFn: async ({ signal }): Promise<Attempt | null> => {
    await initializeGuestSession()
    const response = await apiRequest('/attempts/active', signal)
    return response.status === 204 ? null : response.json()
  },
  staleTime: 0,
})

export function practiceQuery(id: string) {
  return queryOptions({
    queryKey: practiceKey(id),
    queryFn: async ({ signal }): Promise<Attempt> => {
      await initializeGuestSession()
      return (await apiRequest(`/attempts/${encodeURIComponent(id)}`, signal)).json()
    },
    staleTime: 0,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  })
}

async function write<T>(id: string, action: string, method: 'PUT' | 'POST', body?: unknown): Promise<T> {
  const session = await initializeGuestSession()
  const response = await apiRequest(`/attempts/${encodeURIComponent(id)}/${action}`, undefined, {
    method,
    headers: { 'Content-Type': 'application/json', [session.csrfHeaderName]: session.csrfToken },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  return response.status === 204 ? undefined as T : response.json()
}

export const saveAnswer = (id: string, question: string, answer: Answer, revision: number) =>
  write<PracticeQuestion>(id, `answers/${question}`, 'PUT', { answer, revision })
export const confirmAnswer = (id: string, question: string) =>
  write<Feedback>(id, `answers/${question}/confirm`, 'POST')
export const savePosition = (id: string, position: number) =>
  write<{ currentPosition: number }>(id, 'progress', 'PUT', { position })
export const submitPractice = (id: string) => write<Summary>(id, 'submit', 'POST')
export const cancelPractice = (id: string) => write<void>(id, 'cancel', 'POST')

export function answerValue(answer?: Answer) {
  return answer ? ('text' in answer ? answer.text : answer.optionId) : ''
}

