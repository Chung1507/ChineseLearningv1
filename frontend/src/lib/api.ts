export class ApiError extends Error {
  readonly status: number
  readonly problem: { detail?: string; code?: string; attemptId?: string; availableCount?: number; unavailableQuestionIds?: string[]
    issues?: { sheet: string; row: number; column: string; message: string }[]
    scopes?: string[]
  }

  constructor(
    status: number,
    problem: ApiError['problem'],
  ) {
    super(problem.detail ?? (status === 404 ? 'Không tìm thấy nội dung.' : 'Không thể tải dữ liệu.'))
    this.status = status
    this.problem = problem
  }
}

export async function apiRequest(path: string, signal?: AbortSignal, options?: RequestInit) {
  const response = await fetch(`/api/v1${path}`, {
    ...options,
    credentials: 'same-origin',
    signal,
  })

  if (!response.ok) {
    throw new ApiError(response.status, await response.json().catch(() => ({})))
  }

  return response
}
