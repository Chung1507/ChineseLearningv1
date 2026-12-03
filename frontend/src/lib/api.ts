export async function apiRequest(path: string, signal?: AbortSignal) {
  const response = await fetch(`/api/v1${path}`, {
    credentials: 'same-origin',
    signal,
  })

  if (!response.ok) {
    throw new Error(response.status === 404 ? 'Không tìm thấy nội dung.' : 'Không thể tải dữ liệu.')
  }

  return response
}
