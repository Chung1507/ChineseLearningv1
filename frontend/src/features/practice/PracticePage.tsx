import { useEffect, useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Button, Card, Empty, Flex, Modal, Progress, Result, Skeleton, Tag, Typography } from 'antd'
import { Link, Navigate, useNavigate, useParams } from 'react-router'
import { ApiError } from '../../lib/api'
import { skillLabels } from '../../lib/skills'
import { QuestionRenderer } from './QuestionRenderer'
import { ListeningPlayer } from './ListeningPlayer'
import { StrokeCanvas } from './StrokeCanvas'
import {
  activePracticeKey, activePracticeQuery, cancelPractice, confirmAnswer, practiceKey,
  practiceQuery, savePosition, setFlag, submitPractice, answerValue, formatAnswer, draftAnswer, type Attempt, type Feedback, type PracticeQuestion,
} from './practiceApi'
import { useDraftAnswer } from './useDraftAnswer'

const saveLabels = {
  idle: '', pending: 'Chờ lưu', saving: 'Đang lưu…', saved: 'Đã lưu', error: 'Lưu thất bại',
}
const feedbackLabels: Record<Feedback['gradingStatus'], string> = {
  CORRECT: 'Đúng', INCORRECT: 'Sai', PARTIALLY_CORRECT: 'Đúng một phần', UNANSWERED: 'Chưa trả lời',
}

export function ResumePracticeLink() {
  const active = useQuery(activePracticeQuery)
  if (!active.data) return null
  return <Link className="resume-link" to={`/practice/${active.data.attemptId}`}>
    {active.data.mode === 'TEST' ? 'Tiếp tục bài kiểm tra' : 'Tiếp tục bài luyện tập'} <span aria-hidden="true">→</span>
  </Link>
}

function AttemptError({ error, retry }: { error: Error; retry: () => void }) {
  const unavailable = error instanceof ApiError && [400, 401, 403, 404, 409].includes(error.status)
  const title = error instanceof ApiError && error.problem.code === 'ATTEMPT_CLOSED'
    ? 'Bài luyện tập đã hủy'
    : unavailable ? 'Bài luyện tập không còn khả dụng' : 'Không thể tải bài luyện tập'
  return <Result status={unavailable ? 'warning' : 'error'} title={title}
    subTitle={unavailable && title !== 'Bài luyện tập đã hủy'
      ? 'Bài luyện tập không tồn tại, phiên khách đã hết hạn hoặc bạn đang dùng trình duyệt khác.'
      : error.message}
    extra={<Flex justify="center" gap={12} wrap>
      <Link to="/">Về danh sách HSK</Link>
      {!unavailable && <Button onClick={retry}>Thử lại</Button>}
    </Flex>} />
}

export function PracticePage() {
  const { attemptId = '' } = useParams()
  const attempt = useQuery(practiceQuery(attemptId))
  if (attempt.isPending) return <Skeleton active aria-label="Đang tải bài luyện tập" />
  if (attempt.isError) return <AttemptError error={attempt.error} retry={() => void attempt.refetch()} />
  if (attempt.data.status === 'SUBMITTED' || attempt.data.status === 'EXPIRED') return <Navigate to={`/practice/${attemptId}/result`} replace />
  if (attempt.data.status !== 'IN_PROGRESS') {
    return <Result status="warning" title="Bài luyện tập đã kết thúc" extra={<Link to="/">Về danh sách HSK</Link>} />
  }
  const question = attempt.data.questions.find(item => item.position === attempt.data.currentPosition)
  if (!question) return <Empty description="Bài luyện tập không có câu hỏi ở vị trí này." />
  return <Flex vertical gap={12}>
    {attempt.data.expiresAt && <Deadline deadline={attempt.data.expiresAt}
      offset={attempt.data.serverOffsetMs}
      refresh={attempt.refetch} />}
    {question.content.passage && <details key={question.content.stimulusId} open>
      <summary>Đoạn đọc</summary>
      <Typography.Paragraph lang="zh-Hans" style={{ whiteSpace: 'pre-wrap' }}>{question.content.passage}</Typography.Paragraph>
    </details>}
    <PracticeEditor key={question.questionId} attempt={attempt.data} question={question}
      reload={attempt.refetch} />
  </Flex>
}

function Deadline({ deadline, offset, refresh }: { deadline: string; offset: number; refresh: () => Promise<unknown> }) {
  const until = Date.parse(deadline)
  const [seconds, setSeconds] = useState(() => Math.max(0, Math.ceil((until - Date.now() - offset) / 1000)))
  useEffect(() => {
    let refreshing = false
    function tick() {
      const left = Math.max(0, Math.ceil((until - Date.now() - offset) / 1000))
      setSeconds(left)
      if (left === 0 && !refreshing) {
        refreshing = true
        void refresh().finally(() => { refreshing = false })
      }
    }
    const timer = window.setInterval(tick, 1000)
    return () => window.clearInterval(timer)
  }, [until, offset, refresh])
  return <Typography.Text strong role="timer" aria-label="Thời gian còn lại">
    Còn {Math.floor(seconds / 60)}:{String(seconds % 60).padStart(2, '0')}
  </Typography.Text>
}

function PracticeEditor({ attempt, question, reload }: {
  attempt: Attempt; question: PracticeQuestion; reload: () => Promise<{ data?: Attempt }>
}) {
  const id = attempt.attemptId
  const navigate = useNavigate()
  const cache = useQueryClient()
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)
  const [error, setError] = useState('')
  const [dialog, setDialog] = useState<'submit' | 'cancel' | null>(null)
  const [advancing, setAdvancing] = useState(false)
  const heading = useRef<HTMLDivElement>(null)
  const advanceTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)
  const mounted = useRef(false)
  const test = attempt.mode === 'TEST'
  const confirmed = question.status === 'CONFIRMED'
  const confirmedCount = attempt.questions.filter(item =>
    test ? answerValue(item.answer).trim() : item.status === 'CONFIRMED').length
  const remaining = attempt.questions.length - confirmedCount

  useEffect(() => {
    mounted.current = true
    heading.current?.focus()
    return () => {
      mounted.current = false
      clearTimeout(advanceTimer.current)
    }
  }, [])

  function updateQuestion(updated: PracticeQuestion) {
    cache.setQueryData(practiceKey(id), (current: Attempt | undefined) => current && ({
      ...current, questions: current.questions.map(item => item.questionId === updated.questionId ? updated : item),
    }))
  }

  const draft = useDraftAnswer(id, question, updateQuestion)

  function stopAutoAdvance() {
    clearTimeout(advanceTimer.current)
    setAdvancing(false)
  }

  async function run(action: () => Promise<void>, saveDraft = true) {
    if (busyRef.current || draft.composing) return
    stopAutoAdvance()
    busyRef.current = true
    setBusy(true)
    setError('')
    try {
      if (saveDraft) await draft.flush()
      await action()
    } catch (failure) {
      if (failure instanceof ApiError && failure.problem.code === 'ATTEMPT_CLOSED') void reload()
      setError(failure instanceof Error ? failure.message : 'Thao tác chưa hoàn tất. Vui lòng thử lại.')
    } finally {
      busyRef.current = false
      setBusy(false)
    }
  }

  async function move(position: number) {
    const response = await savePosition(id, position)
    cache.setQueryData(practiceKey(id), (current: Attempt | undefined) =>
      current && ({ ...current, currentPosition: response.currentPosition }))
  }

  async function confirm() {
    const feedback = await confirmAnswer(id, question.questionId)
    draft.lock()
    cache.setQueryData(practiceKey(id), (current: Attempt | undefined) => current && ({
      ...current, questions: current.questions.map(item => item.questionId === question.questionId
        ? { ...item, status: 'CONFIRMED', feedback } : item),
    }))
    if (mounted.current && !test && feedback.gradingStatus === 'CORRECT' && question.position < attempt.questions.length) {
      setAdvancing(true)
      advanceTimer.current = setTimeout(() => void run(() => move(question.position + 1), false), 2000)
    }
  }

  function onDialogOk() {
    const action = dialog
    setDialog(null)
    if (action === 'submit') {
      void run(async () => {
        const summary = await submitPractice(id)
        cache.setQueryData(practiceKey(id), (current: Attempt | undefined) =>
          current && ({ ...current, status: summary.status, summary }))
        cache.setQueryData(activePracticeKey, null)
        navigate(`/practice/${id}/result`, { replace: true })
      })
    }
    if (action === 'cancel') {
      void run(async () => {
        await cancelPractice(id)
        draft.lock()
        cache.removeQueries({ queryKey: practiceKey(id), exact: true })
        cache.setQueryData(activePracticeKey, null)
        navigate('/', { replace: true })
      }, false)
    }
  }

  const blocked = busy || draft.composing
  const feedback = question.feedback
  const correct = feedback?.correctAnswer
  const correctLabel = formatAnswer(correct, question.content)

  return (
    <Flex vertical gap={16} className="practice-workspace">
      <Flex wrap gap={8}>
        {(attempt.levelNames ?? []).map(level => <Tag key={level}>{level}</Tag>)}
        <Tag>{skillLabels[question.content.skill]}</Tag>
        <Tag>{test ? 'Kiểm tra' : 'Luyện tập'}</Tag>
      </Flex>
      <div ref={heading} tabIndex={-1}>
        <Typography.Title level={1} className="practice-prompt">Câu {question.position} / {attempt.questions.length}</Typography.Title>
      </div>
      <Progress percent={Math.round(confirmedCount / attempt.questions.length * 100)}
        aria-label={`${confirmedCount} trên ${attempt.questions.length} câu ${test ? 'đã lưu đáp án' : 'đã xác nhận'}`} showInfo={false} />
      <Typography.Text>{confirmedCount} / {attempt.questions.length} câu {test ? 'đã lưu đáp án' : 'đã xác nhận'}</Typography.Text>
      {test && <Flex gap={8} wrap role="group" aria-label="Đi tới câu hỏi">
        {attempt.questions.map(item => <Button key={item.questionId} size="small"
          type={item.position === question.position ? 'primary' : 'default'} disabled={blocked}
          aria-current={item.position === question.position ? 'step' : undefined}
          aria-label={`Câu ${item.position}${item.flagged ? ', đã đánh dấu' : ''}${answerValue(item.answer).trim() ? ', đã lưu' : ''}`}
          onClick={() => void run(() => move(item.position))}>
          {item.position}{item.flagged ? ' ⚑' : ''}{answerValue(item.answer).trim() ? ' ✓' : ''}
        </Button>)}
      </Flex>}
      <Card className="question-card">
        <Flex vertical gap={16}>
          {question.content.stimulusId && question.content.skill === 'LISTENING' &&
            <ListeningPlayer attemptId={id} stimulusId={question.content.stimulusId} />}
          <QuestionRenderer content={question.content} value={draft.value} disabled={confirmed || busy}
            onChange={draft.change} onComposition={draft.compose} />
          {!confirmed && <>
            <div role="status" aria-live="polite">{saveLabels[draft.status]}</div>
            {draft.status === 'error' && <Alert type="error" title={draft.error}
              action={draft.stale
                ? <Button disabled={blocked} onClick={() => void run(async () => {
                  const updated = (await reload()).data?.questions.find(item => item.questionId === question.questionId)
                  if (updated) draft.reset(updated)
                }, false)}>Tải đáp án đã lưu</Button>
                : <Button disabled={blocked} onClick={() => void run(async () => undefined)}>Thử lưu lại</Button>} />}
            {!test && <Button type="primary" disabled={blocked || !answerValue(draftAnswer(question.content.type, draft.value)).trim()} onClick={() => void run(confirm)}>
              Xác nhận đáp án
            </Button>}
          </>}
          {test && question.content.type === 'SINGLE_CHOICE' && draft.value &&
            <Button disabled={blocked} onClick={() => draft.change('')}>Bỏ chọn đáp án</Button>}
          {test && <Button disabled={blocked} aria-pressed={question.flagged}
            onClick={() => void run(async () => updateQuestion(await setFlag(id, question.questionId, !question.flagged)))}>
            {question.flagged ? 'Bỏ đánh dấu' : 'Đánh dấu câu'}
          </Button>}
          {feedback && <Alert
            type={feedback.gradingStatus === 'CORRECT' ? 'success' : 'info'}
            showIcon
            title={`${feedbackLabels[feedback.gradingStatus]} · ${feedback.earnedScore}/${feedback.maxScore} điểm`}
            description={<Flex vertical gap={4}>
              <Typography.Text>Đáp án đúng: {correctLabel}</Typography.Text>
              {correct && 'strokes' in correct && <StrokeCanvas strokes={correct.strokes} disabled />}
              {feedback.explanation && <Typography.Text>{feedback.explanation}</Typography.Text>}
              {advancing && <Typography.Text type="secondary" role="status">
                Tự chuyển sang câu tiếp theo sau 2 giây…
              </Typography.Text>}
            </Flex>}
          />}
        </Flex>
      </Card>
      {error && <Alert type="error" title={error} />}
      <Flex className="practice-actions" justify="space-between" gap={12} wrap>
        <Flex gap={8} wrap>
          <Button disabled={blocked || question.position <= 1}
            onClick={() => void run(() => move(question.position - 1))}>Câu trước</Button>
          <Button disabled={blocked || question.position >= attempt.questions.length}
            onClick={() => void run(() => move(question.position + 1))}>
            {confirmed ? 'Câu tiếp theo' : 'Bỏ qua / Câu tiếp theo'}
          </Button>
        </Flex>
        <Flex gap={8} wrap>
          <Button disabled={blocked} onClick={() => void run(async () => {
            await savePosition(id, question.position)
            void cache.invalidateQueries({ queryKey: activePracticeKey })
            navigate('/')
          })}>Lưu và thoát</Button>
          <Button danger disabled={blocked} onClick={() => { stopAutoAdvance(); setDialog('cancel') }}>Hủy bài</Button>
          <Button type="primary" disabled={blocked} onClick={() => { stopAutoAdvance(); setDialog('submit') }}>Nộp bài</Button>
        </Flex>
      </Flex>
      <Modal open={dialog !== null} title={dialog === 'submit' ? 'Nộp bài?' : 'Hủy bài?'}
        okText={dialog === 'submit' ? 'Nộp bài' : 'Hủy bài'} cancelText="Quay lại"
        okButtonProps={{ danger: dialog === 'cancel', disabled: blocked }}
        onOk={onDialogOk} onCancel={() => setDialog(null)}>
        {dialog === 'submit'
          ? test ? 'Hệ thống chấm các đáp án đã lưu. Câu bỏ trống được 0 điểm.'
            : `Còn ${remaining} câu chưa xác nhận. Các câu này được 0 điểm, kể cả khi đã lưu nháp.`
          : 'Bạn sẽ không thể tiếp tục bài luyện này sau khi hủy.'}
      </Modal>
    </Flex>
  )
}
