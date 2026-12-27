import { useEffect, useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Button, Card, Flex, Input, Modal, Result, Select, Table, Tag, Typography } from 'antd'
import { Link } from 'react-router'
import { ApiError } from '../../lib/api'
import { skillLabels, skills } from '../../lib/skills'
import { useAccount } from '../account/useAccount'
import {
  batchKey, batchesKey, createBatch, deleteBatch, fetchBatch, fetchBatches, fetchSchema, importBatch,
  reviewBatch, saveBatch, templateUrl, transitionBatch, validateWorkbook,
  type Batch, type Issue, type Schema, type Workbook, type WorkbookRow,
} from './cmsApi'

const phases = { DRAFT: 'Bản nháp', PUBLISHED: 'Đã xuất bản', ROLLED_BACK: 'Đã hoàn tác' }
const dates = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })
const reviewStates = {
  PENDING: { label: 'Chờ duyệt', color: undefined },
  APPROVED: { label: 'Đã duyệt', color: 'blue' },
  REJECTED: { label: 'Từ chối', color: 'red' },
  PUBLISHED: { label: 'Đã xuất bản', color: 'green' },
}
const emptyReviewFilter = { search: '', lesson: '', skill: '', status: '' }

function searchable(value = '') {
  return value.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replace(/đ/g, 'd').trim()
}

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
  const [rowEdit, setRowEdit] = useState<WorkbookRow>()
  const [selected, setSelected] = useState<string[]>([])
  const [reviewFilter, setReviewFilter] = useState(emptyReviewFilter)
  const [reviewPagination, setReviewPagination] = useState({ current: 1, pageSize: 8 })
  const [note, setNote] = useState('')
  const [issues, setIssues] = useState<Issue[]>([])
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const [confirm, setConfirm] = useState<'publish' | 'rollback' | 'delete' | 'approveAll' | 'approveFiltered'>()
  const editing = batch.status === 'DRAFT'
  const reviewable = editing || (batch.status === 'PUBLISHED' && batch.current)
  const questionRows = (batch.workbook.sheets.QUESTIONS ?? []).filter(row => row.cells.external_id?.trim())
  const publishedIds = new Set(batch.publishedIds)
  const reviewStatus = (id: string): keyof typeof reviewStates =>
    publishedIds.has(id) ? 'PUBLISHED' : batch.reviews[id]?.decision ?? 'PENDING'
  const keyword = searchable(reviewFilter.search)
  const filterActive = !!(keyword || reviewFilter.lesson || reviewFilter.skill || reviewFilter.status)
  const filteredQuestions = questionRows.filter(({ cells }) =>
    (!reviewFilter.lesson || cells.lesson_id?.trim() === reviewFilter.lesson)
    && (!reviewFilter.skill || cells.skill?.trim() === reviewFilter.skill)
    && (!reviewFilter.status || reviewStatus(cells.external_id.trim()) === reviewFilter.status)
    && (!keyword || searchable(cells.external_id).includes(keyword) || searchable(cells.prompt).includes(keyword)))
  const approvable = (questions: WorkbookRow[]) => [...new Set(questions.map(row => row.cells.external_id.trim()))]
    .filter(id => reviewStatus(id) === 'PENDING' || reviewStatus(id) === 'REJECTED')
  const approvableIds = approvable(questionRows)
  const filteredIds = approvable(filteredQuestions)
  const isApproval = confirm === 'approveAll' || confirm === 'approveFiltered'
  const approvalIds = confirm === 'approveFiltered' ? filteredIds : approvableIds
  const rejectedCount = approvalIds.filter(id => reviewStatus(id) === 'REJECTED').length
  const lessonOptions = (batch.workbook.sheets.LESSONS ?? [])
    .filter(row => row.cells.external_id?.trim())
    .map(({ cells }) => ({ value: cells.external_id.trim(), label: `${cells.lesson_no ? `Bài ${cells.lesson_no} · ` : ''}${cells.title || cells.external_id}` }))
  const rows = workbook.sheets[sheet] ?? []
  const current = rows.find(row => row.row === rowEdit?.row)
  const columns = schema[sheet] ?? []
  const rowPending = !!rowEdit && (!current ||
    columns.some(column => (rowEdit.cells[column] ?? '') !== (current.cells[column] ?? '')))
  const unsaved = dirty || rowPending
  const metadata = Object.fromEntries((workbook.sheets.METADATA ?? []).map(row => [row.cells.key, row.cells.value]))
  const scopes = (metadata.skills ?? '').split(',').filter(Boolean).map(skill => `HSK${metadata.hsk}:${skill.trim()}`)

  useEffect(() => { reportDirty(unsaved) }, [reportDirty, unsaved])

  function changeReviewFilter(next: typeof emptyReviewFilter) {
    setReviewFilter(next)
    setSelected([])
    setReviewPagination(previous => ({ ...previous, current: 1 }))
  }

  function change(next: WorkbookRow[]) {
    setWorkbook({ sheets: { ...workbook.sheets, [sheet]: next } })
    setDirty(true)
    setIssues([])
    setMessage('')
  }

  function update(result: Batch) {
    setWorkbook(result.workbook)
    setDirty(false)
    setRowEdit(undefined)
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
      } else if (action === 'approveAll' || action === 'approveFiltered') {
        if (unsaved || !reviewable || !approvalIds.length) return
        update(await reviewBatch(batch, approvalIds, 'APPROVED', note))
        setNote('')
        setMessage(`Đã duyệt ${approvalIds.length} câu ${action === 'approveFiltered' ? 'theo bộ lọc.' : 'trong lô.'}`)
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
      {unsaved && <Tag color="warning">Chưa lưu</Tag>}
    </Flex>
    <Flex wrap gap={8}>
      {editing && <Button type="primary" disabled={!dirty || rowPending || busy} onClick={() => void run(async () => {
        const result = await saveBatch(batch, workbook)
        update(result)
        setMessage('Đã lưu bản nháp.')
      })}>Lưu bản nháp</Button>}
      <Button disabled={busy || rowPending} onClick={validate}>Kiểm tra workbook</Button>
      <Button disabled={busy} onClick={onClone}>Sao chép thành bản nháp</Button>
      {editing && <Button danger disabled={busy || unsaved} onClick={() => setConfirm('delete')}>Xóa bản nháp</Button>}
      {reviewable && <Button type="primary" disabled={unsaved || busy} onClick={() => setConfirm('publish')}>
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
        if (unsaved && !window.confirm('Bỏ thay đổi chưa lưu để tải nội dung trên server?')) return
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
          <Select aria-label="Chọn sheet" value={sheet} style={{ minWidth: 240 }} disabled={busy || rowPending}
            onChange={name => { setSheet(name); setRowEdit(undefined) }}
            options={Object.keys(schema).map(name => ({ label: name, value: name }))} />
          {editing && <Button disabled={busy || rowPending || rows.length >= 4000} onClick={() => {
            const occupied = new Set(rows.map(row => row.row))
            let next = 2
            while (occupied.has(next)) next++
            setRowEdit({ row: next, cells: {} })
          }}>Thêm dòng</Button>}
        </Flex>
        <Table size="small" dataSource={rows} rowKey="row" pagination={{ pageSize: 8, hideOnSinglePage: true }}
          scroll={{ x: Math.max(520, columns.length * 110) }} columns={[
            { title: 'Dòng', dataIndex: 'row', render: (number: number) =>
              <Button type="link" disabled={busy || rowPending}
                onClick={() => setRowEdit(rows.find(row => row.row === number))}>{number}</Button> },
            ...columns.map(column => ({ title: column, ellipsis: true, render: (_: unknown, row: WorkbookRow) => row.cells[column] })),
          ]} />
        {rowEdit && <Card size="small" title={`${sheet} · Dòng ${rowEdit.row}`} extra={editing && current &&
          <Button danger size="small" disabled={busy || rowPending} onClick={() => {
            change(rows.filter(row => row.row !== current.row))
            setRowEdit(undefined)
          }}>Xóa dòng</Button>}>
          <Flex vertical gap={10}>{columns.map(column => <label key={column} style={{ display: 'block' }}>
            {column}
            <Input.TextArea aria-label={column} value={rowEdit.cells[column] ?? ''} disabled={!editing || busy}
              maxLength={12000} autoSize={{ minRows: 1, maxRows: 6 }}
              onChange={event => setRowEdit({ ...rowEdit, cells: { ...rowEdit.cells, [column]: event.target.value } })} />
          </label>)}</Flex>
          <Flex gap={8} wrap align="center" style={{ marginTop: 12 }}>
            {editing && <Button type="primary" disabled={busy} onClick={() => {
              if (rowPending) change([...rows.filter(row => row.row !== rowEdit.row), rowEdit].sort((a, b) => a.row - b.row))
              setRowEdit(undefined)
            }}>Đồng ý</Button>}
            <Button disabled={busy} onClick={() => setRowEdit(undefined)}>Quay lại</Button>
            {editing && <Typography.Text type="secondary">Sau khi đồng ý, bấm Lưu bản nháp để ghi thay đổi.</Typography.Text>}
          </Flex>
        </Card>}
      </Flex>
    </Card>
    <Card title="Duyệt câu hỏi">
      <Flex vertical gap={12}>
        <Flex gap={8} wrap>
          <Input aria-label="Tìm câu hỏi" placeholder="Tìm theo mã hoặc nội dung câu hỏi" allowClear
            value={reviewFilter.search} disabled={busy} style={{ flex: '1 1 240px' }}
            onChange={event => changeReviewFilter({ ...reviewFilter, search: event.target.value })} />
          <Select aria-label="Lọc theo bài học" placeholder="Tất cả bài học" allowClear disabled={busy}
            value={reviewFilter.lesson || undefined} options={lessonOptions} style={{ minWidth: 180, maxWidth: '100%' }}
            onChange={value => changeReviewFilter({ ...reviewFilter, lesson: value ?? '' })} />
          <Select aria-label="Lọc theo nhóm kiến thức" placeholder="Tất cả nhóm" allowClear disabled={busy}
            value={reviewFilter.skill || undefined} style={{ minWidth: 150 }}
            options={skills.map(skill => ({ value: skill, label: skillLabels[skill] }))}
            onChange={value => changeReviewFilter({ ...reviewFilter, skill: value ?? '' })} />
          <Select aria-label="Lọc theo trạng thái duyệt" placeholder="Tất cả trạng thái" allowClear disabled={busy}
            value={reviewFilter.status || undefined} style={{ minWidth: 170 }}
            options={Object.entries(reviewStates).map(([value, state]) => ({ value, label: state.label }))}
            onChange={value => changeReviewFilter({ ...reviewFilter, status: value ?? '' })} />
          <Button disabled={busy || !filterActive} onClick={() => changeReviewFilter(emptyReviewFilter)}>Xóa bộ lọc</Button>
        </Flex>
        <Typography.Text type="secondary" role="status">{filteredQuestions.length} / {questionRows.length} câu hỏi</Typography.Text>
        <Table size="small" dataSource={filteredQuestions}
          rowKey={row => row.cells.external_id.trim()} scroll={{ x: 650 }}
          locale={{ emptyText: 'Không có câu hỏi phù hợp với bộ lọc.' }}
          pagination={{
            ...reviewPagination,
            current: Math.min(reviewPagination.current, Math.max(1, Math.ceil(filteredQuestions.length / reviewPagination.pageSize))),
            hideOnSinglePage: true,
            onChange: (current, pageSize) => setReviewPagination({ current, pageSize }),
          }}
          expandable={{ expandedRowRender: row => {
            const key = row.cells.external_id.trim()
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
            getCheckboxProps: row => ({ disabled: unsaved || busy || publishedIds.has(row.cells.external_id.trim()) }),
            onChange: keys => setSelected(keys.map(String)) } : undefined} columns={[
              { title: 'Mã', render: (_, row) => row.cells.external_id },
              { title: 'Câu hỏi', render: (_, row) => row.cells.prompt },
              { title: 'Duyệt', render: (_, row) => {
                const state = reviewStates[reviewStatus(row.cells.external_id.trim())]
                return <Tag color={state.color}>{state.label}</Tag>
              } },
              { title: 'Ghi chú', render: (_, row) => batch.reviews[row.cells.external_id.trim()]?.note },
            ]} />
        {reviewable && <>
          <Input aria-label="Ghi chú duyệt" placeholder="Ghi chú duyệt" maxLength={2000} value={note}
            onChange={event => setNote(event.target.value)} />
          <Flex wrap gap={8}>
            {filterActive && <Button type="primary" disabled={unsaved || busy || !filteredIds.length}
              onClick={() => setConfirm('approveFiltered')}>Duyệt theo bộ lọc ({filteredIds.length})</Button>}
            <Button type={filterActive ? 'default' : 'primary'} disabled={unsaved || busy || !approvableIds.length}
              onClick={() => setConfirm('approveAll')}>Duyệt tất cả ({approvableIds.length})</Button>
            {(['APPROVED', 'REJECTED'] as const).map(decision => <Button key={decision}
              disabled={!selected.length || unsaved || busy} onClick={() => void run(async () => {
                update(await reviewBatch(batch, selected, decision, note))
                setNote('')
              })}>{decision === 'APPROVED' ? 'Duyệt câu đã chọn' : 'Từ chối câu đã chọn'}</Button>)}
          </Flex>
        </>}
      </Flex>
    </Card>
    <Modal open={!!confirm} onCancel={() => setConfirm(undefined)} onOk={confirmAction}
      title={confirm === 'approveFiltered' ? 'Duyệt câu hỏi theo bộ lọc?'
        : confirm === 'approveAll' ? 'Duyệt tất cả câu chưa được duyệt?'
        : confirm === 'rollback' ? 'Hoàn tác lô đã xuất bản?' : confirm === 'delete' ? 'Xóa bản nháp?' : 'Xuất bản câu đã duyệt?'}
      okText={isApproval ? 'Xác nhận duyệt' : 'Xác nhận'} cancelText="Quay lại"
      okButtonProps={{ danger: confirm === 'rollback' || confirm === 'delete', disabled: busy }}>
      {confirm === 'rollback' ? 'Khôi phục bản hoạt động liền trước cho toàn bộ phạm vi của lô.'
        : confirm === 'delete' ? 'Dữ liệu chưa xuất bản và lịch sử duyệt của bản nháp sẽ bị xóa.'
          : isApproval ? <>
            Duyệt {approvalIds.length} câu {confirm === 'approveFiltered'
              ? 'phù hợp với bộ lọc trên tất cả các trang.' : 'trên tất cả các trang của lô.'}
            {rejectedCount > 0 && <> Trong số này có {rejectedCount} câu đã bị từ chối.</>}
            {' '}Bạn vẫn cần bấm xuất bản để đưa các câu đã duyệt vào ngân hàng hoạt động.
          </>
          : editing ? `Thay ngân hàng câu hỏi đang hoạt động ở ${scopes.join(', ')} bằng các câu đã duyệt của lô này.`
            : 'Thêm các câu mới được duyệt vào đúng bản phát hành hiện tại.'}
    </Modal>
  </Flex>
}
