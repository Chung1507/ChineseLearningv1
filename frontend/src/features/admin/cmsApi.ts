import { apiRequest } from '../../lib/api'
import { initializeGuestSession } from '../../lib/guestSession'

export type WorkbookRow = { row: number; cells: Record<string, string> }
export type Workbook = { sheets: Record<string, WorkbookRow[]> }
export type Schema = Record<string, string[]>
export type Issue = { sheet: string; row: number; column: string; message: string }
export type Phase = 'DRAFT' | 'PUBLISHED' | 'ROLLED_BACK'
export type BatchSummary = { id: string; status: Phase; revision: number; createdAt: string; source: string }
export type Batch = {
  id: string; status: Phase; revision: number; fileHash: string | null; workbook: Workbook
  reviews: Record<string, { decision: 'APPROVED' | 'REJECTED'; note: string }>
  publishedIds: string[]
  releases: { scope: string; id: string; previous: string | null; status: 'ACTIVE' | 'RETIRED' }[]
  current: boolean
}

const root = '/admin/cms'
export const templateUrl = '/api/v1/admin/cms/template'
export const batchesKey = ['cms-batches'] as const
export const batchKey = (id: string) => ['cms-batch', id] as const

async function read<T>(path: string, signal: AbortSignal): Promise<T> {
  return (await apiRequest(root + path, signal)).json()
}

async function mutate<T>(path: string, method: 'POST' | 'PUT' | 'DELETE', value?: unknown): Promise<T> {
  const session = await initializeGuestSession()
  const headers: Record<string, string> = { [session.csrfHeaderName]: session.csrfToken }
  if (value !== undefined && !(value instanceof FormData)) headers['Content-Type'] = 'application/json'
  const response = await apiRequest(root + path, undefined, {
    method, headers,
    body: value === undefined ? undefined : value instanceof FormData ? value : JSON.stringify(value),
  })
  return response.status === 204 ? undefined as T : response.json()
}

export const fetchSchema = (signal: AbortSignal) => read<Schema>('/schema', signal)
export const fetchBatches = (page: number, signal: AbortSignal) =>
  read<{ items: BatchSummary[]; hasNext: boolean }>(`/batches?page=${page}`, signal)
export const fetchBatch = (id: string, signal: AbortSignal) => read<Batch>(`/batches/${id}`, signal)
export const createBatch = (copyFrom?: string) => mutate<Batch>(
  copyFrom ? `/batches?copyFrom=${encodeURIComponent(copyFrom)}` : '/batches', 'POST')
export function importBatch(file: File) {
  const data = new FormData()
  data.append('file', file)
  return mutate<Batch>('/import', 'POST', data)
}
export const saveBatch = (batch: Batch, workbook: Workbook) =>
  mutate<Batch>(`/batches/${batch.id}`, 'PUT', { revision: batch.revision, workbook })
export const validateWorkbook = (workbook: Workbook) => mutate<{ issues: Issue[] }>('/validate', 'POST', workbook)
export const reviewBatch = (batch: Batch, questionIds: string[], decision: 'APPROVED' | 'REJECTED', note: string) =>
  mutate<Batch>(`/batches/${batch.id}/review`, 'POST', { revision: batch.revision, questionIds, decision, note })
export const transitionBatch = (batch: Batch, action: 'publish' | 'rollback') =>
  mutate<Batch>(`/batches/${batch.id}/${action}`, 'POST', { revision: batch.revision })
export const deleteBatch = (batch: Batch) => mutate<void>(`/batches/${batch.id}?revision=${batch.revision}`, 'DELETE')
