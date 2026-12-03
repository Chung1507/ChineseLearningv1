import { queryOptions } from '@tanstack/react-query'
import { apiRequest } from '../../lib/api'

export type HskLevel = { id: string; levelNo: number; name: string }
export type Lesson = { id: string; levelId: string; lessonNo: number; title: string }
export type Vocabulary = { id: string; hanzi: string; pinyin: string; meaningVi: string }

async function getJson<T>(path: string, signal: AbortSignal): Promise<T> {
  const response = await apiRequest(path, signal)
  return response.json()
}

export const levelsQuery = queryOptions({
  queryKey: ['levels'],
  queryFn: ({ signal }) => getJson<HskLevel[]>('/levels', signal),
})

export function lessonsQuery(levelId: string) {
  return queryOptions({
    queryKey: ['lessons', levelId],
    queryFn: ({ signal }) => getJson<Lesson[]>(`/levels/${encodeURIComponent(levelId)}/lessons`, signal),
  })
}

export function lessonQuery(lessonId: string) {
  return queryOptions({
    queryKey: ['lesson', lessonId],
    queryFn: ({ signal }) => getJson<Lesson>(`/lessons/${encodeURIComponent(lessonId)}`, signal),
  })
}

export function vocabularyQuery(lessonId: string, keyword: string) {
  const search = new URLSearchParams({ q: keyword })
  return queryOptions({
    queryKey: ['vocabulary', lessonId, keyword],
    queryFn: ({ signal }) =>
      getJson<Vocabulary[]>(`/lessons/${encodeURIComponent(lessonId)}/items?${search}`, signal),
  })
}
