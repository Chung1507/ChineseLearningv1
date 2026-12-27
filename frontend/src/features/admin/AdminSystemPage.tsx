import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Button, Card, Flex, Form, Input, InputNumber, Modal, Result, Table, Tabs, Tag, Typography } from 'antd'
import { Link } from 'react-router'
import { useAccount } from '../account/useAccount'
import { readSystem, settingsQuery, writeSystem, type Audit, type ManagedUser, type Policy, type Settings, type UserAction } from '../../lib/systemApi'

const date = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })
const fields: { key: keyof Policy; label: string; max: number }[] = [
  { key: 'activeAttemptLimit', label: 'Bài đang làm tối đa mỗi tài khoản', max: 10 },
  { key: 'maxQuestions', label: 'Số câu tối đa mỗi bài mới', max: 200 },
  { key: 'maxTestMinutes', label: 'Thời gian kiểm tra tối đa (phút)', max: 180 },
  { key: 'testAudioPlays', label: 'Lượt nghe mỗi đoạn trong bài kiểm tra', max: 5 },
  { key: 'guestDays', label: 'Phiên khách không hoạt động (ngày)', max: 30 },
  { key: 'inactiveDays', label: 'Bài tài khoản bỏ dở (ngày)', max: 365 },
  { key: 'completedDays', label: 'Bài đã hoàn thành (ngày)', max: 730 },
  { key: 'cancelledDays', label: 'Bài đã hủy (ngày)', max: 90 },
]
const actions = { LOCK: 'Khóa tài khoản', UNLOCK: 'Mở khóa', REVOKE: 'Thu hồi phiên' }

export default function AdminSystemPage() {
  const account = useAccount()
  if (account.isPending) return <Typography.Text role="status">Đang kiểm tra quyền…</Typography.Text>
  if (account.isError) return <Alert type="error" title={account.error.message} />
  if (account.data?.user?.role !== 'ADMIN') return <Result status="403" title="Cần quyền quản trị"
    extra={<Link to="/">Về trang chủ</Link>} />
  return <Flex vertical gap={16}>
    <Link to="/">Về trang chủ</Link>
    <Typography.Title level={1}>Quản trị hệ thống</Typography.Title>
    <Tabs items={[
      { key: 'users', label: 'Tài khoản', children: <UsersPanel /> },
      { key: 'logins', label: 'Lịch sử đăng nhập', children: <LoginsPanel /> },
      { key: 'settings', label: 'Cấu hình', children: <SettingsPanel /> },
    ]} />
  </Flex>
}

function UsersPanel() {
  const cache = useQueryClient()
  const [input, setInput] = useState('')
  const [term, setTerm] = useState('')
  const [page, setPage] = useState(0)
  const [selected, setSelected] = useState<{ user: ManagedUser; action: UserAction }>()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const users = useQuery({
    queryKey: ['admin-users', term, page],
    queryFn: ({ signal }) => readSystem<{ items: ManagedUser[]; hasNext: boolean }>(
      '/admin/users?' + new URLSearchParams({ q: term, page: String(page) }), signal),
  })

  async function apply() {
    if (!selected || busy) return
    setBusy(true)
    setError('')
    try {
      await writeSystem('/admin/users/' + selected.user.id, 'PUT', { action: selected.action })
      setSelected(undefined)
      await cache.invalidateQueries({ queryKey: ['admin-users'] })
      void cache.invalidateQueries({ queryKey: ['account'] })
    } catch (failure) {
      setSelected(undefined)
      setError(failure instanceof Error ? failure.message : 'Không thể cập nhật tài khoản.')
    } finally {
      setBusy(false)
    }
  }
  return <Flex vertical gap={12}>
    <Input.Search type="search" aria-label="Tìm tài khoản" placeholder="Tìm theo tên hoặc email" value={input} maxLength={120}
      onChange={event => setInput(event.target.value)} onSearch={value => { setTerm(value.trim()); setPage(0) }} />
    {(error || users.error) && <Alert type="error" title={error || users.error?.message} />}
    <Table size="small" rowKey="id" dataSource={users.data?.items ?? []} loading={users.isFetching}
      pagination={false} scroll={{ x: 700 }} columns={[
        { title: 'Tài khoản', render: (_, user) => <Flex vertical><strong>{user.displayName || 'Chưa đặt tên'}</strong>{user.email}</Flex> },
        { title: 'Quyền', dataIndex: 'role' },
        { title: 'Trạng thái', render: (_, user) => <Tag>{user.status === 'ACTIVE' ? 'Hoạt động' : 'Đã khóa'}</Tag> },
        { title: 'Ngày tạo', render: (_, user) => date.format(new Date(user.createdAt)) },
        { title: 'Thao tác', render: (_, user) => <Flex gap={8}>
          <Button onClick={() => setSelected({ user, action: user.status === 'ACTIVE' ? 'LOCK' : 'UNLOCK' })}>
            {user.status === 'ACTIVE' ? 'Khóa' : 'Mở khóa'}
          </Button>
          <Button disabled={user.status === 'LOCKED'} onClick={() => setSelected({ user, action: 'REVOKE' })}>Thu hồi phiên</Button>
        </Flex> },
      ]} />
    <Flex gap={8}>
      <Button disabled={!page || users.isFetching} onClick={() => setPage(page - 1)}>Trang trước</Button>
      <Button disabled={!users.data?.hasNext || users.isFetching} onClick={() => setPage(page + 1)}>Trang sau</Button>
    </Flex>
    <Modal open={!!selected} title={selected && actions[selected.action]} confirmLoading={busy}
      onCancel={() => { if (!busy) setSelected(undefined) }} onOk={() => void apply()} okText="Xác nhận" cancelText="Quay lại">
      {selected && (selected.user.email || selected.user.displayName || selected.user.id)}
    </Modal>
  </Flex>
}

type Login = { id: number; email: string | null; displayName: string | null; createdAt: string }

function LoginsPanel() {
  const [term, setTerm] = useState('')
  const [page, setPage] = useState(0)
  const logins = useQuery({
    queryKey: ['admin-logins', term, page],
    queryFn: ({ signal }) => readSystem<{ items: Login[]; hasNext: boolean }>(
      '/admin/logins?' + new URLSearchParams({ q: term, page: String(page) }), signal),
  })

  return <Flex vertical gap={12}>
    <Input.Search type="search" aria-label="Tìm lượt đăng nhập" placeholder="Tìm theo tên hoặc email" maxLength={120}
      onSearch={value => { setTerm(value.trim()); setPage(0) }} />
    {logins.error && <Alert type="error" title={logins.error.message} />}
    <Table size="small" rowKey="id" dataSource={logins.data?.items ?? []} loading={logins.isFetching}
      pagination={false} scroll={{ x: 480 }} locale={{ emptyText: 'Chưa có lượt đăng nhập phù hợp.' }} columns={[
        { title: 'Tài khoản', render: (_, login) => <Flex vertical><strong>{login.displayName || 'Chưa đặt tên'}</strong>{login.email}</Flex> },
        { title: 'Thời điểm đăng nhập', render: (_, login) => date.format(new Date(login.createdAt)) },
      ]} />
    <Flex gap={8}>
      <Button disabled={!page || logins.isFetching} onClick={() => setPage(page - 1)}>Trang trước</Button>
      <Button disabled={!logins.data?.hasNext || logins.isFetching} onClick={() => setPage(page + 1)}>Trang sau</Button>
    </Flex>
  </Flex>
}

function SettingsPanel() {
  const current = useQuery(settingsQuery)
  const audit = useQuery({
    queryKey: ['settings-audit'], queryFn: ({ signal }) => readSystem<Audit[]>('/admin/settings/audit', signal),
  })
  return <Flex vertical gap={12}>
    {current.error && <Alert type="error" title={current.error.message} />}
    {current.data && <PolicyForm key={current.data.revision} current={current.data} refresh={() => void current.refetch()} />}
    {audit.error && <Alert type="error" title={audit.error.message} />}
    <Card title="Lịch sử thay đổi cấu hình">
      <Table size="small" rowKey="id" dataSource={audit.data ?? []} pagination={{ pageSize: 8 }} scroll={{ x: 480 }} columns={[
        { title: 'Thời điểm', render: (_, row) => date.format(new Date(row.createdAt)) },
        { title: 'Thay đổi', render: (_, row) => {
          const versions = JSON.parse(row.metadata) as { before: Policy; after: Policy }
          return fields.filter(field => versions.before[field.key] !== versions.after[field.key]).map(field =>
            <div key={field.key}>{field.label} · {versions.before[field.key]} → {versions.after[field.key]}</div>)
        } },
      ]} />
    </Card>
  </Flex>
}

function PolicyForm({ current, refresh }: { current: Settings; refresh: () => void }) {
  const cache = useQueryClient()
  const [pending, setPending] = useState<Policy>()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  async function save() {
    if (!pending || busy) return
    setBusy(true)
    setError('')
    try {
      const result = await writeSystem<Settings>('/admin/settings', 'PUT', { revision: current.revision, policy: pending })
      setPending(undefined)
      cache.setQueryData(settingsQuery.queryKey, result)
      void cache.invalidateQueries({ queryKey: ['settings-audit'] })
      void cache.invalidateQueries({ queryKey: ['practice-availability'] })
    } catch (failure) {
      setPending(undefined)
      setError(failure instanceof Error ? failure.message : 'Không thể lưu cấu hình.')
    } finally {
      setBusy(false)
    }
  }
  return <Card title="Quy tắc hệ thống">
    {error && <Alert type="error" title={error} action={<Button onClick={refresh}>Tải lại</Button>} />}
    <Form layout="vertical" initialValues={current.policy} onFinish={(policy: Policy) => setPending(policy)}>
      {fields.map(field => <Form.Item key={field.key} name={field.key} label={field.label}
        rules={[{ required: true, type: 'integer', min: 1, max: field.max, message: `Nhập số nguyên từ 1 đến ${field.max}.` }]}>
        <InputNumber precision={0} min={1} max={field.max} />
      </Form.Item>)}
      <Button type="primary" htmlType="submit">Lưu cấu hình</Button>
    </Form>
    <Modal open={!!pending} title="Áp dụng cấu hình?" confirmLoading={busy}
      onOk={() => void save()} onCancel={() => { if (!busy) setPending(undefined) }} okText="Áp dụng" cancelText="Quay lại">
      Quy tắc làm bài áp dụng cho bài mới. Thời hạn lưu dữ liệu mới áp dụng cho cả dữ liệu hiện có.
    </Modal>
  </Card>
}
