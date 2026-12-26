import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Button, Card, Dropdown, Empty, Flex, Skeleton, Tag, Typography } from 'antd'
import { Link, useSearchParams } from 'react-router'
import { apiRequest } from '../../lib/api'
import { initializeGuestSession } from '../../lib/guestSession'
import { activePracticeKey, practiceKey } from '../practice/practiceApi'

import { useAccount } from './useAccount'

type Entry = {
  attemptId: string
  mode: 'PRACTICE' | 'TEST'
  status: 'IN_PROGRESS' | 'SUBMITTED' | 'EXPIRED' | 'CANCELLED'
  startedAt: string
  expiresAt: string | null
  earnedScore: number | null
  maxScore: number
}
type History = { items: Entry[]; hasNext: boolean }

const statuses = {
  IN_PROGRESS: 'Đang làm', SUBMITTED: 'Đã nộp', EXPIRED: 'Hết giờ', CANCELLED: 'Đã hủy',
}
const formatDate = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })
const historyKey = ['attempt-history'] as const

async function accountAction(path: string) {
  const session = await initializeGuestSession()
  return apiRequest(path, undefined, { method: 'POST', headers: { [session.csrfHeaderName]: session.csrfToken } })
}

export function AccountNav() {
  const account = useAccount()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function logout() {
    setBusy(true)
    setError('')
    try {
      await accountAction('/logout')
      window.location.replace('/')
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : 'Không thể đăng xuất.')
      setBusy(false)
    }
  }

  if (account.isError) return <Button size="small" onClick={() => void account.refetch()}>Tải lại tài khoản</Button>
  if (!account.data?.user) return account.data?.googleEnabled
    ? <a className="sign-in-link" href="/oauth2/authorization/google">Đăng nhập với Google <span aria-hidden="true">↗</span></a> : null
  const { user } = account.data
  const name = user.displayName || user.email || 'Tài khoản Google'
  return <div className="account-menu">
    <Dropdown trigger={['click']} placement="bottomRight" menu={{ items: [
      { key: 'history', label: <Link to="/history">Lịch sử bài làm</Link> },
      ...(user.role === 'ADMIN' ? [{ key: 'admin', label: <Link to="/admin/content">Quản trị nội dung</Link> }] : []),
      { type: 'divider' },
      { key: 'logout', label: 'Đăng xuất', danger: true, disabled: busy, onClick: () => void logout() },
    ] }}>
      <Button className="account-trigger" aria-haspopup="menu" aria-label={`Tài khoản ${name}`} loading={busy}>
        <span className="account-initial" aria-hidden="true">{Array.from(name)[0].toLocaleUpperCase('vi')}</span>
        <span className="account-name">{name}</span>
        <span aria-hidden="true">⌄</span>
      </Button>
    </Dropdown>
    {error && <Alert className="account-error" type="error" title={error} />}
  </div>
}

export function AccountHome() {
  const account = useAccount()
  const [search, setSearch] = useSearchParams()
  const cache = useQueryClient()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const guest = useQuery({
    queryKey: ['claimable-guest-attempt'],
    queryFn: async ({ signal }): Promise<string | null> => {
      const response = await apiRequest('/attempts/guest-active', signal)
      return response.status === 204 ? null : response.json()
    },
    enabled: !!account.data?.user,
    staleTime: 0,
  })

  async function claim(id: string) {
    setBusy(true)
    setError('')
    try {
      await accountAction(`/attempts/${id}/claim`)
      await Promise.all([
        cache.invalidateQueries({ queryKey: historyKey }),
        cache.invalidateQueries({ queryKey: activePracticeKey }),
        cache.invalidateQueries({ queryKey: practiceKey(id) }),
        guest.refetch(),
      ])
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : 'Không thể chuyển bài khách.')
    } finally {
      setBusy(false)
    }
  }

  return <>
    {search.get('login') === 'failed' && <Alert type="error" title="Không thể đăng nhập với Google."
      closable onClose={() => setSearch({}, { replace: true })} />}
    {guest.isError && <Alert type="error" title={guest.error.message}
      action={<Button onClick={() => void guest.refetch()}>Kiểm tra lại</Button>} />}
    {guest.data && <Alert type="info" title="Trình duyệt này có bài khách đang làm."
      action={<Button loading={busy} onClick={() => void claim(guest.data!)}>Chuyển vào tài khoản</Button>} />}
    {error && <Alert type="error" title={error} action={<Link to="/history">Xem bài đang làm</Link>} />}
  </>
}

export function HistoryPage() {
  const account = useAccount()
  const [page, setPage] = useState(0)
  const [status, setStatus] = useState<Entry['status'] | ''>('')
  const history = useQuery({
    queryKey: [...historyKey, status, page],
    queryFn: async ({ signal }): Promise<History> => {
      const search = new URLSearchParams({ page: String(page) })
      if (status) search.set('status', status)
      return (await apiRequest(`/attempts?${search}`, signal)).json()
    },
    enabled: !!account.data?.user,
    staleTime: 0,
  })

  if (account.isPending) return <Skeleton active />
  if (account.isError) return <Alert type="error" title={account.error.message} />
  if (!account.data?.user) return <Alert type="info" title="Đăng nhập để xem lịch sử."
    action={account.data?.googleEnabled && <a href="/oauth2/authorization/google">Đăng nhập với Google</a>} />
  return <Flex vertical gap={12} className="history-page">
    <Link className="back-link" to="/"><span aria-hidden="true">← </span>Về trang chủ</Link>
    <Typography.Title level={1}>Lịch sử bài làm</Typography.Title>
    <label>Trạng thái{' '}
      <select value={status} onChange={event => { setStatus(event.target.value as Entry['status'] | ''); setPage(0) }}>
        <option value="">Tất cả</option>
        {Object.entries(statuses).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
    </label>
    {history.isPending && <Skeleton active />}
    {history.isError && <Alert type="error" title={history.error.message}
      action={<Button onClick={() => void history.refetch()}>Thử lại</Button>} />}
    {history.data?.items.length === 0 && <Empty description="Chưa có bài làm." />}
    {history.data?.items.map(entry => <Card key={entry.attemptId} size="small">
      <Flex className="history-entry" wrap gap={12} align="center">
        <Typography.Text strong>{entry.mode === 'TEST' ? 'Kiểm tra' : 'Luyện tập'}</Typography.Text>
        <Tag>{statuses[entry.status]}</Tag>
        <Typography.Text>{formatDate.format(new Date(entry.startedAt))}</Typography.Text>
        {entry.earnedScore !== null && <Typography.Text>{entry.earnedScore}/{entry.maxScore} điểm</Typography.Text>}
        {entry.status === 'IN_PROGRESS' && <Link to={`/practice/${entry.attemptId}`}>Tiếp tục</Link>}
        {['SUBMITTED', 'EXPIRED'].includes(entry.status) && <Link to={`/practice/${entry.attemptId}/result`}>Xem kết quả</Link>}
      </Flex>
    </Card>)}
    {(page > 0 || history.data?.hasNext) && <Flex gap={8}>
      <Button disabled={page === 0 || history.isFetching} onClick={() => setPage(page - 1)}>Trang trước</Button>
      <Button disabled={!history.data?.hasNext || history.isFetching} onClick={() => setPage(page + 1)}>Trang sau</Button>
    </Flex>}
  </Flex>
}
