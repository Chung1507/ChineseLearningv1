import { useRef, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, Flex, InputNumber, Radio, Result, Spin, Tag, Typography } from 'antd'
import { Link, useLocation, useNavigate, useParams } from 'react-router'
import { ApiError, apiRequest } from '../../lib/api'
import { initializeGuestSession } from '../../lib/guestSession'

type Scope = { levelIds: string[]; lessonIds: string[]; itemIds: string[] }
type Preview = { availableCount: number; sufficient: boolean }
type CreatedAttempt = { attemptId: string; status: string; questionCount: number }

const presets = [10, 20, 30, 50, 100]
const minQuestions = 1
const maxQuestions = 200

async function sendConfiguration<T>(path: string, scope: Scope, questionCount: number, signal?: AbortSignal): Promise<T> {
  const session = await initializeGuestSession()
  const response = await apiRequest(path, signal, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', [session.csrfHeaderName]: session.csrfToken },
    body: JSON.stringify({ scope, questionCount, mode: 'PRACTICE', skills: ['VOCABULARY'] }),
  })
  return response.json()
}

export function PracticeConfigurationPage({ scope, labels }: {
  scope: Scope
  labels: { levels: string[]; lessons: string[]; items: string[] }
}) {
  const navigate = useNavigate()
  const hasScope = scope.levelIds.length + scope.lessonIds.length + scope.itemIds.length > 0
  const [selection, setSelection] = useState<number | 'custom'>(20)
  const [customCount, setCustomCount] = useState<number | null>(null)
  const [creating, setCreating] = useState(false)
  const [creationError, setCreationError] = useState<string>()
  const [activeAttemptId, setActiveAttemptId] = useState<string>()
  const creatingRef = useRef(false)
  const preview = useQuery({
    queryKey: ['practice-availability', scope],
    queryFn: ({ signal }) => sendConfiguration<Preview>('/attempts/preview', scope, minQuestions, signal),
    enabled: hasScope,
    staleTime: 0,
  })

  const count = selection === 'custom' ? customCount : selection
  const available = preview.data?.availableCount
  const validCount = count !== null && Number.isInteger(count) && count >= minQuestions && count <= maxQuestions
  const canStart = validCount && available !== undefined && count <= available && !preview.isError && !preview.isFetching

  async function start() {
    if (creatingRef.current || !canStart || count === null) return
    creatingRef.current = true
    setCreating(true)
    setCreationError(undefined)
    setActiveAttemptId(undefined)
    try {
      const attempt = await sendConfiguration<CreatedAttempt>('/attempts', scope, count)
      navigate(`/practice/${attempt.attemptId}`, { state: { questionCount: attempt.questionCount } })
    } catch (error) {
      setCreationError(error instanceof Error ? error.message : 'Không thể tạo bài luyện.')
      if (error instanceof ApiError && error.problem.code === 'ACTIVE_ATTEMPT_EXISTS') {
        setActiveAttemptId(error.problem.attemptId)
      }
      if (error instanceof ApiError && error.problem.code === 'INSUFFICIENT_QUESTIONS') {
        void preview.refetch()
      }
    } finally {
      creatingRef.current = false
      setCreating(false)
    }
  }

  if (!hasScope) {
    return <Result title="Hãy chọn kiến thức muốn luyện" extra={<Link to="/">Xem cấp độ HSK</Link>} />
  }

  return (
    <>
      <Link to="/">Chỉnh lựa chọn kiến thức</Link>
      <Typography.Title level={1}>Cấu hình luyện tập</Typography.Title>
      <Card>
        <Flex vertical gap={16}>
          <Flex wrap gap={8} aria-label="Phạm vi kiến thức">
            {scope.levelIds.length > 0 && <Tag>{scope.levelIds.length} cấp độ HSK</Tag>}
            {scope.lessonIds.length > 0 && <Tag>{scope.lessonIds.length} bài học</Tag>}
            {scope.itemIds.length > 0 && <Tag>{scope.itemIds.length} từ vựng</Tag>}
          </Flex>
          <Flex vertical gap={4}>
            {!!labels.levels.length && <Typography.Text>Cấp độ · {labels.levels.join(', ')}</Typography.Text>}
            {!!labels.lessons.length && <Typography.Text>Bài học · {labels.lessons.join(', ')}</Typography.Text>}
            {!!labels.items.length && <Typography.Text>Từ vựng · {labels.items.join(', ')}</Typography.Text>}
          </Flex>
          <Typography.Text>Chế độ luyện tập · Nhóm từ vựng</Typography.Text>
          {preview.isFetching && <Spin aria-label="Đang kiểm tra ngân hàng câu hỏi" />}
          {preview.isError && (
            <Alert type="error" title={preview.error.message}
              action={<Button onClick={() => void preview.refetch()}>Thử lại</Button>} />
          )}
          {available !== undefined && <Typography.Text strong>{available} câu khả dụng</Typography.Text>}
          <Radio.Group aria-label="Số câu hỏi" value={selection} onChange={event => setSelection(event.target.value)}>
            <Flex wrap gap={8}>
              {presets.map(preset => (
                <Radio.Button key={preset} value={preset} disabled={available === undefined || preset > available}>
                  {preset} câu
                </Radio.Button>
              ))}
              <Radio.Button value="custom">Tùy chỉnh</Radio.Button>
            </Flex>
          </Radio.Group>
          {selection === 'custom' && (
            <InputNumber aria-label="Nhập số câu tùy chỉnh" min={minQuestions} max={maxQuestions}
              value={customCount} onChange={setCustomCount} placeholder="1–200 câu" />
          )}
          {count !== null && (!validCount || (available !== undefined && count > available)) && (
            <Typography.Text type="danger">
              {!validCount ? 'Nhập số nguyên từ 1 đến 200.' : `Chọn tối đa ${available} câu cho phạm vi này.`}
            </Typography.Text>
          )}
          {creationError && <Alert type="error" title={creationError}
            action={activeAttemptId && <Link to={`/practice/${activeAttemptId}`}>Mở bài đang làm</Link>} />}
          <Button type="primary" loading={creating} disabled={!canStart || creating} onClick={() => void start()}>
            Bắt đầu luyện tập
          </Button>
        </Flex>
      </Card>
    </>
  )
}

export function PracticePlaceholder() {
  const { attemptId } = useParams()
  const { state } = useLocation()
  const count = typeof state?.questionCount === 'number' ? `${state.questionCount} câu · ` : ''
  return <Result title="Bài luyện tập đã sẵn sàng" subTitle={`${count}Mã bài ${attemptId}`}
    extra={<Link to="/">Về danh sách HSK</Link>} />
}
