import { queryOptions } from '@tanstack/react-query'
import { apiRequest } from '../../lib/api'
import { initializeGuestSession } from '../../lib/guestSession'

export type Point = [number, number]
export type Strokes = Point[][]
export type Answer = { text: string } | { optionId: string } | { optionIds: string[] }
  | { boolean: boolean | null } | { map: Record<string, string> } | { tokenIds: string[] } | { strokes: Strokes }
export type QuestionType = 'SINGLE_CHOICE' | 'HANZI_INPUT' | 'PINYIN_INPUT' | 'MULTIPLE_CHOICE'
  | 'TRUE_FALSE' | 'FILL_IN_BLANK' | 'MATCHING' | 'WORD_ORDER' | 'HANDWRITING' | 'TRANSLATION'
export type Choice = { id: string; text: string }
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
    type: QuestionType
    text: string
    skill: import('../../lib/skills').Skill
    options: Choice[]
    blanks?: Choice[]
    left?: Choice[]
    right?: Choice[]
    tokens?: Choice[]
    target?: string
    stimulusId?: string
    passage?: string
  }
  status: 'UNANSWERED' | 'DRAFT' | 'CONFIRMED'
  answer?: Answer
  revision: number
  flagged: boolean
  feedback?: Feedback
}
export type Summary = {
  status: 'SUBMITTED' | 'EXPIRED'
  earnedScore: number
  maxScore: number
  scorePercentage: number
  unanswered: number
}
type AttemptResponse = {
  attemptId: string
  status: 'IN_PROGRESS' | 'SUBMITTED' | 'CANCELLED' | 'EXPIRED'
  currentPosition: number
  mode: 'PRACTICE' | 'TEST'
  expiresAt: string | null
  serverTime: string
  levelNames: string[]
  questions: PracticeQuestion[]
  summary: Summary | null
}

export type Attempt = AttemptResponse & { serverOffsetMs: number }

async function readAttempt(response: Response): Promise<Attempt> {
  const data: AttemptResponse = await response.json()
  return { ...data, serverOffsetMs: Date.parse(data.serverTime) - Date.now() }
}

export const activePracticeKey = ['practice', 'active'] as const
export const practiceKey = (id: string) => ['practice', 'detail', id] as const

export const activePracticeQuery = queryOptions({
  queryKey: activePracticeKey,
  queryFn: async ({ signal }): Promise<Attempt | null> => {
    await initializeGuestSession()
    const response = await apiRequest('/attempts/active', signal)
    return response.status === 204 ? null : readAttempt(response)
  },
  staleTime: 0,
})

export function practiceQuery(id: string) {
  return queryOptions({
    queryKey: practiceKey(id),
    queryFn: async ({ signal }): Promise<Attempt> => {
      await initializeGuestSession()
      return readAttempt(await apiRequest(`/attempts/${encodeURIComponent(id)}`, signal))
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
export const setFlag = (id: string, question: string, flagged: boolean) =>
  write<PracticeQuestion>(id, `questions/${question}/flag`, 'PUT', { flagged })
export const savePosition = (id: string, position: number) =>
  write<{ currentPosition: number }>(id, 'progress', 'PUT', { position })
export const submitPractice = (id: string) => write<Summary>(id, 'submit', 'POST')
export const cancelPractice = (id: string) => write<void>(id, 'cancel', 'POST')

export function answerValue(answer?: Answer | null) {
  if (!answer) return ''
  if ('text' in answer) return answer.text
  if ('optionId' in answer) return answer.optionId
  if ('boolean' in answer && answer.boolean === null) return ''
  if (Object.values(answer).every(value => typeof value === 'object' && value !== null
    && Object.values(value).every(entry => entry === ''))) return ''
  return JSON.stringify(answer)
}

export function draftAnswer(type: QuestionType, value: string): Answer {
  switch (type) {
    case 'SINGLE_CHOICE': return { optionId: value }
    case 'HANZI_INPUT': case 'PINYIN_INPUT': case 'TRANSLATION': return { text: value }
    default: return value ? JSON.parse(value) as Answer : blankAnswers[type]
  }
}

const blankAnswers = {
  MULTIPLE_CHOICE: { optionIds: [] }, TRUE_FALSE: { boolean: null }, FILL_IN_BLANK: { map: {} },
  MATCHING: { map: {} }, WORD_ORDER: { tokenIds: [] }, HANDWRITING: { strokes: [] },
}

export function formatAnswer(answer: Answer | null | undefined, content: PracticeQuestion['content']): string {
  if (!answer) return '—'
  const option = (id: string, items: Choice[]) => items.find(item => item.id === id)?.text ?? id
  if ('text' in answer) return answer.text || '—'
  if ('optionId' in answer) return option(answer.optionId, content.options) || '—'
  if ('optionIds' in answer) return answer.optionIds.map(id => option(id, content.options)).join(', ') || '—'
  if ('boolean' in answer) return answer.boolean === null ? '—' : answer.boolean ? 'Đúng' : 'Sai'
  if ('tokenIds' in answer) return answer.tokenIds.map(id => option(id, content.tokens ?? [])).join(' ') || '—'
  if ('strokes' in answer) return answer.strokes.length ? `${answer.strokes.length} nét` : '—'
  return Object.entries(answer.map).filter(([, value]) => value).map(([id, value]) =>
    `${option(id, (content.type === 'MATCHING' ? content.left : content.blanks) ?? [])}: ${option(value, content.right ?? [])}`).join(' · ') || '—'
}

export async function fetchAudio(id: string, stimulusId: string, signal: AbortSignal) {
  const session = await initializeGuestSession()
  return apiRequest(`/attempts/${id}/audio/${stimulusId}/play`, signal, {
    method: 'POST', headers: { [session.csrfHeaderName]: session.csrfToken },
  })
}

