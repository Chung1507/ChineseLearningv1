import { queryOptions } from '@tanstack/react-query'
import { apiRequest } from '../../lib/api'
import { initializeGuestSession } from '../../lib/guestSession'
import type { Answer, Feedback, PracticeQuestion, Summary } from '../practice/practiceApi'

export type RetryMode = 'INCORRECT_ONLY' | 'ALL_QUESTIONS'
type Item = { id: string; hanzi: string | null; pinyin: string | null; meaningVi: string }
export type Breakdown = {
  id: string
  label: string
  questionCount: number
  gradedCount: number
  earnedScore: number
  maxScore: number
  scorePercentage: number
}
export type Review = {
  questionId: string
  position: number
  content: PracticeQuestion['content']
  userAnswer: Answer | null
  correctAnswer: Answer
  confirmed: boolean
  gradingStatus: Feedback['gradingStatus']
  earnedScore: number
  maxScore: number
  explanation: string | null
  items: Item[]
}
type ResultReport = Summary & {
  mode: string
  status: 'SUBMITTED' | 'EXPIRED'
  levelNames: string[]
  knowledgeGroups: string[]
  questionCount: number
  correct: number
  incorrect: number
  partiallyCorrect: number
  startedAt: string
  finishedAt: string
  elapsedSeconds: number
  bySkill: Breakdown[]
  byType: Breakdown[]
  byLesson: Breakdown[]
  byItem: Breakdown[]
  recommendations: { item: Item; reason: string }[]
  questions: Review[]
}

export function resultQuery(id: string) {
  return queryOptions({
    queryKey: ['practice', 'result', id],
    queryFn: async ({ signal }): Promise<ResultReport> => {
      await initializeGuestSession()
      return (await apiRequest(`/attempts/${encodeURIComponent(id)}/result`, signal)).json()
    },
  })
}

export async function retryAttempt(id: string, mode: RetryMode, acceptedUnavailableIds: string[] = []): Promise<{
  attemptId: string
}> {
  const session = await initializeGuestSession()
  const action = mode === 'INCORRECT_ONLY' ? 'retry-wrong' : 'retry'
  return (await apiRequest(`/attempts/${encodeURIComponent(id)}/${action}`, undefined, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', [session.csrfHeaderName]: session.csrfToken },
    body: JSON.stringify(mode === 'INCORRECT_ONLY' ? { acceptedUnavailableIds } : { mode, acceptedUnavailableIds }),
  })).json()
}

