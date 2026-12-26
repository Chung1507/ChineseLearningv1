import { useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Button, Card, Flex, Input, Modal, Result, Select, Table, Tag, Typography } from 'antd'
import { Link } from 'react-router'
import { ApiError } from '../../lib/api'
import { useAccount } from '../account/useAccount'
import {
  batchKey, batchesKey, createBatch, deleteBatch, fetchBatch, fetchBatches, fetchSchema, importBatch,
  reviewBatch, saveBatch, templateUrl, transitionBatch, validateWorkbook,
  type Batch, type Issue, type Schema, type Workbook, type WorkbookRow,
} from './cmsApi'

const phases = { DRAFT: 'Bản nháp', PUBLISHED: 'Đã xuất bản', ROLLED_BACK: 'Đã hoàn tác' }
const dates = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })

function Failure({ error }: { error: unknown }) {
  if (!error) return null
  const scopes = error instanceof ApiError ? error.problem.scopes : undefined
  return <Alert type="error" showIcon
    title={error instanceof Error ? error.message : 'Không thể hoàn thành thao tác.'}
    description={scopes?.join(', ')} />
}

function IssueTable({ issues }: { issues: Issue[] }) {
  if (!issues.length) return null
  return <Table size="small" aria-label="Lỗi theo ô" dataSource={issues}
    rowKey={issue => `${issue.sheet}:${issue.row}:${issue.column}:${issue.message}`}
    pagination={{ pageSize: 8, hideOnSinglePage: true }} scroll={{ x: 550 }} columns={[
      { title: 'Sheet', dataIndex: 'sheet' }, { title: 'Dòng', dataIndex: 'row' },
      { title: 'Cột', dataIndex: 'column' }, { title: 'Lỗi', dataIndex: 'message' },
    ]} />
}

export function AdminContentPage() {
  const account = useAccount()
  if (account.isPending) return <Typography.Text role="status">Đang kiểm tra quyền quản trị…</Typography.Text>
  if (account.isError) return <Failure error={account.error} />
  if (account.data?.user?.role !== 'ADMIN') return <Result status="403" title="Cần quyền quản trị nội dung"
    extra={<Link to="/">Về trang chủ</Link>} />
  return <AdminWorkspace />
}

function AdminWorkspace() {
  const cache = useQueryClient()
  const [id, setId] = useState('')
  const [page, setPage] = useState(0)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const [dirty, setDirty] = useState(false)
  const input = useRef<HTMLInputElement>(null)
  const directory = useQuery({
    queryKey: [...batchesKey, page], queryFn: ({ signal }) => fetchBatches(page, signal), staleTime: 0,
  })
  const schema = useQuery({ queryKey: ['cms-schema'], queryFn: ({ signal }) => fetchSchema(signal) })
  const detail = useQuery({ queryKey: batchKey(id), queryFn: ({ signal }) => fetchBatch(id, signal),
    enabled: !!id, refetchOnWindowFocus: false, refetchOnReconnect: false })

  function canLeave() {
    return !dirty || window.confirm('Bỏ thay đổi chưa lưu trong bản nháp hiện tại?')
  }

  function choose(batchId: string) {
    if (batchId === id || !canLeave()) return
    setDirty(false)
    setId(batchId)
    setError(undefined)
  }

  async function create(run: () => Promise<Batch>) {
    if (busy || !canLeave()) return
    setBusy(true)
    setError(undefined)
    try {
      const result = await run()
      setDirty(false)
      setPage(0)
      setId(result.id)
      cache.setQueryData(batchKey(result.id), result)
      void cache.invalidateQueries({ queryKey: batchesKey })
    } catch (failure) {
      setError(failure)
    } finally {
      setBusy(false)
    }
  }

  return <Flex vertical gap={16} className="admin-page">
    <Link className="back-link" to="/"><span aria-hidden="true">← </span>Về trang chủ</Link>
    <Typography.Title level={1}>Quản trị nội dung</Typography.Title>
    <Flex wrap gap={8}>
      <Button type="primary" disabled={busy} onClick={() => void create(() => createBatch())}>Tạo bản nháp</Button>
      <Button disabled={busy} onClick={() => input.current?.click()}>Nhập .xlsx</Button>
      <input ref={input} aria-label="Chọn workbook .xlsx" type="file" accept=".xlsx" hidden onChange={event => {
        const file = event.target.files?.[0]
        event.target.value = ''
        if (file) void create(() => importBatch(file))
      }} />
      <Button href={templateUrl} download>Tải mẫu Excel</Button>
    </Flex>
    <Failure error={error ?? directory.error ?? schema.error ?? detail.error} />
    <IssueTable issues={error instanceof ApiError ? error.problem.issues ?? [] : []} />
    <Card title="Các lô nội dung">
      <Table size="small" rowKey="id" dataSource={directory.data?.items ?? []} loading={directory.isFetching}
        pagination={false} scroll={{ x: 480 }} columns={[
          { title: 'Nguồn', render: (_, row) => <Button type="link" disabled={busy}
            onClick={() => choose(row.id)}>{row.source || 'Bản nháp chưa đặt nguồn'}</Button> },
          { title: 'Trạng thái', render: (_, row) => <Tag>{phases[row.status]}</Tag> },
          { title: 'Ngày tạo', render: (_, row) => dates.format(new Date(row.createdAt)) },
        ]} />
      <Flex gap={8}>
        <Button disabled={page === 0 || directory.isFetching} onClick={() => setPage(page - 1)}>Trang trước</Button>
        <Button disabled={!directory.data?.hasNext || directory.isFetching} onClick={() => setPage(page + 1)}>Trang sau</Button>
      </Flex>
    </Card>
    {id && detail.isPending && <Typography.Text role="status">Đang tải lô…</Typography.Text>}
    {detail.data && schema.data && <BatchEditor key={detail.data.id} batch={detail.data} schema={schema.data}
      reportDirty={setDirty} onClone={() => void create(() => createBatch(id))}
      onDeleted={() => { setId(''); setDirty(false); void cache.invalidateQueries({ queryKey: batchesKey }) }} />}
  </Flex>
}

function BatchEditor({ batch, schema, reportDirty, onClone, onDeleted }: {
  batch: Batch; schema: Schema; reportDirty: (dirty: boolean) => void; onClone: () => void; onDeleted: () => void
}) {
  const cache = useQueryClient()
  const [workbook, setWorkbook] = useState<Workbook>(batch.workbook)
  const [dirty, setDirty] = useState(false)
  const [sheet, setSheet] = useState('METADATA')
  const [line, setLine] = useState<number>()
  const [selected, setSelected] = useState<string[]>([])
  const [note, setNote] = useState('')
  const [issues, setIssues] = useState<Issue[]>([])
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const [confirm, setConfirm] = useState<'publish' | 'rollback' | 'delete'>()
  const editing = batch.status === 'DRAFT'
  const reviewable = editing || (batch.status === 'PUBLISHED' && batch.current)
  const rows = workbook.sheets[sheet] ?? []
  const current = rows.find(row => row.row === line)
  const columns = schema[sheet] ?? []
  const metadata = Object.fromEntries((workbook.sheets.METADATA ?? []).map(row => [row.cells.key, row.cells.value]))
  const scopes = (metadata.skills ?? '').split(',').filter(Boolean).map(skill => `HSK${metadata.hsk}:${skill.trim()}`)

  function change(next: WorkbookRow[]) {
    setWorkbook({ sheets: { ...workbook.sheets, [sheet]: next } })
    setDirty(true)
    reportDirty(true)
    setIssues([])
    setMessage('')
  }

  function update(result: Batch) {
    setWorkbook(result.workbook)
    setDirty(false)
    reportDirty(false)
    setSelected([])
    cache.setQueryData(batchKey(result.id), result)
    void cache.invalidateQueries({ queryKey: batchesKey })
    void cache.invalidateQueries({ queryKey: ['lessons'] })
    void cache.invalidateQueries({ queryKey: ['lesson'] })
    void cache.invalidateQueries({ queryKey: ['knowledge-items'] })
    void cache.invalidateQueries({ queryKey: ['practice-availability'] })
  }

  async function run(action: () => Promise<void>) {
    if (busy) return
    setBusy(true)
    setError(undefined)
    setIssues([])
    setMessage('')
    try {
      await action()
    } catch (failure) {
      setError(failure)
      if (failure instanceof ApiError) setIssues(failure.problem.issues ?? [])
    } finally {
      setBusy(false)
    }
  }

  function validate() {
    void run(async () => {
      const result = await validateWorkbook(workbook)
      setIssues(result.issues)
      if (!result.issues.length) setMessage('Không phát hiện lỗi cấu trúc hoặc nội dung workbook.')
    })
  }

  function confirmAction() {
    const action = confirm
    setConfirm(undefined)
    if (!action) return
    void run(async () => {
      if (action === 'delete') {
        await deleteBatch(batch)
        onDeleted()
      } else {
        update(await transitionBatch(batch, action))
        setMessage(action === 'publish' ? 'Đã xuất bản các câu được duyệt.' : 'Đã khôi phục phạm vi trước đó.')
      }
    })
  }

  return <Flex vertical gap={16}>
    <Flex wrap gap={8} align="center">
      <Typography.Title level={2} style={{ margin: 0 }}>{metadata.source || 'Bản nháp nội dung'}</Typography.Title>
      <Tag>{phases[batch.status]}</Tag>
      {dirty && <Tag color="warning">Chưa lưu</Tag>}
    </Flex>
    <Flex wrap gap={8}>
      {editing && <Button type="primary" disabled={!dirty || busy} onClick={() => void run(async () => {
        const result = await saveBatch(batch, workbook)
        update(result)
        setMessage('Đã lưu bản nháp.')
      })}>Lưu bản nháp</Button>}
      <Button disabled={busy} onClick={validate}>Kiểm tra workbook</Button>
      <Button disabled={busy} onClick={onClone}>Sao chép thành bản nháp</Button>
      {editing && <Button danger disabled={busy || dirty} onClick={() => setConfirm('delete')}>Xóa bản nháp</Button>}
      {reviewable && <Button type="primary" disabled={dirty || busy} onClick={() => setConfirm('publish')}>
        {editing ? 'Xuất bản thay phạm vi' : 'Xuất bản bổ sung'}
      </Button>}
      {batch.status === 'PUBLISHED' && <Button danger disabled={busy || !batch.current}
        onClick={() => setConfirm('rollback')}>Hoàn tác xuất bản</Button>}
    </Flex>
    {batch.releases.length > 0 && <Flex wrap gap={8}>{batch.releases.map(release =>
      <Tag key={release.id} color={release.status === 'ACTIVE' ? 'green' : undefined}>
        {release.scope} · {release.status === 'ACTIVE' ? 'Đang hoạt động' : 'Đã ngừng'}
      </Tag>)}</Flex>}
    {error instanceof ApiError && error.problem.code === 'CMS_STALE_REVISION' &&
      <Button onClick={() => void run(async () => {
        if (dirty && !window.confirm('Bỏ thay đổi chưa lưu để tải nội dung trên server?')) return
        const result = await cache.fetchQuery({ queryKey: batchKey(batch.id), staleTime: 0,
          queryFn: ({ signal }) => fetchBatch(batch.id, signal) })
        update(result)
      })}>Tải bản mới</Button>}
    <Failure error={error} />
    {message && <Alert type="success" title={message} />}
    <IssueTable issues={issues} />
    <Card title="Dữ liệu workbook">
      <Flex vertical gap={12}>
        <Flex wrap gap={8}>
          <Select aria-label="Chọn sheet" value={sheet} style={{ minWidth: 240 }}
            onChange={name => { setSheet(name); setLine(undefined) }}
            options={Object.keys(schema).map(name => ({ label: name, value: name }))} />
          {editing && <Button disabled={busy || rows.length >= 4000} onClick={() => {
            const occupied = new Set(rows.map(row => row.row))
            let next = 2
            while (occupied.has(next)) next++
            change([...rows, { row: next, cells: {} }].sort((a, b) => a.row - b.row))
            setLine(next)
          }}>Thêm dòng</Button>}
        </Flex>
        <Table size="small" dataSource={rows} rowKey="row" pagination={{ pageSize: 8, hideOnSinglePage: true }}
          scroll={{ x: Math.max(520, columns.length * 110) }} columns={[
            { title: 'Dòng', dataIndex: 'row', render: (number: number) =>
              <Button type="link" onClick={() => setLine(number)}>{number}</Button> },
            ...columns.map(column => ({ title: column, ellipsis: true, render: (_: unknown, row: WorkbookRow) => row.cells[column] })),
          ]} />
        {current && <Card size="small" title={`${sheet} · Dòng ${current.row}`} extra={editing &&
          <Button danger size="small" disabled={busy} onClick={() => {
            change(rows.filter(row => row.row !== current.row))
            setLine(undefined)
          }}>Xóa dòng</Button>}>
          <Flex vertical gap={10}>{columns.map(column => <label key={column} style={{ display: 'block' }}>
            {column}
            <Input.TextArea aria-label={column} value={current.cells[column] ?? ''} disabled={!editing || busy}
              maxLength={12000} autoSize={{ minRows: 1, maxRows: 6 }}
              onChange={event => change(rows.map(row => row.row === current.row
                ? { ...row, cells: { ...row.cells, [column]: event.target.value } } : row))} />
          </label>)}</Flex>
        </Card>}
      </Flex>
    </Card>
    <Card title="Duyệt câu hỏi">
      <Flex vertical gap={12}>
        <Table size="small" dataSource={(batch.workbook.sheets.QUESTIONS ?? []).filter(row => row.cells.external_id)}
          rowKey={row => row.cells.external_id} pagination={{ pageSize: 8, hideOnSinglePage: true }} scroll={{ x: 650 }}
          expandable={{ expandedRowRender: row => {
            const key = row.cells.external_id
            const book = batch.workbook.sheets
            const answer = book.QUESTION_ANSWERS?.find(entry => entry.cells.question_id === key)
            const options = book.QUESTION_OPTIONS?.filter(entry => entry.cells.question_id === key) ?? []
            const stimulus = [...(book.PASSAGES ?? []), ...(book.LISTENING_SCRIPTS ?? [])]
              .find(entry => entry.cells.external_id === row.cells.stimulus_id)
            return <Flex vertical gap={4}>
              <Typography.Text>{row.cells.skill} · {row.cells.type} · {row.cells.lesson_id}</Typography.Text>
              {stimulus && <Typography.Paragraph>{stimulus.cells.text}</Typography.Paragraph>}
              {options.map(entry => <Typography.Text key={entry.row}>
                {entry.cells.role} · {entry.cells.id} · {entry.cells.text}
              </Typography.Text>)}
              {answer && <Typography.Text code>{answer.cells.answer}</Typography.Text>}
              <Typography.Text>{row.cells.explanation}</Typography.Text>
            </Flex>
          } }}
          rowSelection={reviewable ? { selectedRowKeys: selected, preserveSelectedRowKeys: true,
            getCheckboxProps: row => ({ disabled: dirty || busy || batch.publishedIds.includes(row.cells.external_id) }),
            onChange: keys => setSelected(keys.map(String)) } : undefined} columns={[
              { title: 'Mã', render: (_, row) => row.cells.external_id },
              { title: 'Câu hỏi', render: (_, row) => row.cells.prompt },
              { title: 'Duyệt', render: (_, row) => {
                const id = row.cells.external_id
                const review = batch.reviews[id]
                return batch.publishedIds.includes(id) ? <Tag color="green">Đã xuất bản</Tag>
                  : review?.decision === 'APPROVED' ? <Tag color="blue">Đã duyệt</Tag>
                    : review?.decision === 'REJECTED' ? <Tag color="red">Từ chối</Tag> : <Tag>Chờ duyệt</Tag>
              } },
              { title: 'Ghi chú', render: (_, row) => batch.reviews[row.cells.external_id]?.note },
            ]} />
        {reviewable && <>
          <Input aria-label="Ghi chú duyệt" placeholder="Ghi chú duyệt" maxLength={2000} value={note}
            onChange={event => setNote(event.target.value)} />
          <Flex wrap gap={8}>
            {(['APPROVED', 'REJECTED'] as const).map(decision => <Button key={decision}
              disabled={!selected.length || dirty || busy} onClick={() => void run(async () => {
                update(await reviewBatch(batch, selected, decision, note))
                setNote('')
              })}>{decision === 'APPROVED' ? 'Duyệt câu đã chọn' : 'Từ chối câu đã chọn'}</Button>)}
          </Flex>
        </>}
      </Flex>
    </Card>
    <Modal open={!!confirm} onCancel={() => setConfirm(undefined)} onOk={confirmAction}
      title={confirm === 'rollback' ? 'Hoàn tác lô đã xuất bản?' : confirm === 'delete' ? 'Xóa bản nháp?' : 'Xuất bản câu đã duyệt?'}
      okText="Xác nhận" cancelText="Quay lại" okButtonProps={{ danger: confirm !== 'publish' }}>
      {confirm === 'rollback' ? 'Khôi phục bản hoạt động liền trước cho toàn bộ phạm vi của lô.'
        : confirm === 'delete' ? 'Dữ liệu chưa xuất bản và lịch sử duyệt của bản nháp sẽ bị xóa.'
          : editing ? `Thay ngân hàng câu hỏi đang hoạt động ở ${scopes.join(', ')} bằng các câu đã duyệt của lô này.`
            : 'Thêm các câu mới được duyệt vào đúng bản phát hành hiện tại.'}
    </Modal>
  </Flex>
}
