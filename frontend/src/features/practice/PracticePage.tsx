import { useEffect, useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Button, Card, Empty, Flex, Modal, Progress, Result, Skeleton, Tag, Typography } from 'antd'
import { Link, Navigate, useNavigate, useParams } from 'react-router'
import { ApiError } from '../../lib/api'
import { QuestionRenderer } from './QuestionRenderer'
import {
  activePracticeKey, activePracticeQuery, cancelPractice, confirmAnswer, practiceKey,
  practiceQuery, savePosition, submitPractice, type Attempt, type Feedback, type PracticeQuestion,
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
  return <Link to={`/practice/${active.data.attemptId}`}>Tiếp tục bài luyện tập</Link>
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
  if (attempt.data.status === 'SUBMITTED') return <Navigate to={`/practice/${attemptId}/result`} replace />
  if (attempt.data.status !== 'IN_PROGRESS') {
    return <Result status="warning" title="Bài luyện tập đã kết thúc" extra={<Link to="/">Về danh sách HSK</Link>} />
  }
  const question = attempt.data.questions.find(item => item.position === attempt.data.currentPosition)
  if (!question) return <Empty description="Bài luyện tập không có câu hỏi ở vị trí này." />
  return <PracticeEditor key={question.questionId} attempt={attempt.data} question={question} />
}

function PracticeEditor({ attempt, question }: { attempt: Attempt; question: PracticeQuestion }) {
  const id = attempt.attemptId
  const navigate = useNavigate()
  const cache = useQueryClient()
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)
  const [error, setError] = useState('')
  const [dialog, setDialog] = useState<'submit' | 'cancel' | null>(null)
  const heading = useRef<HTMLDivElement>(null)
  const confirmed = question.status === 'CONFIRMED'
  const confirmedCount = attempt.questions.filter(item => item.status === 'CONFIRMED').length
  const remaining = attempt.questions.length - confirmedCount

  useEffect(() => { heading.current?.focus() }, [])

  function updateQuestion(updated: PracticeQuestion) {
    cache.setQueryData(practiceKey(id), (current: Attempt | undefined) => current && ({
      ...current, questions: current.questions.map(item => item.questionId === updated.questionId ? updated : item),
    }))
  }

  const draft = useDraftAnswer(id, question, updateQuestion)

  async function run(action: () => Promise<void>, saveDraft = true) {
    if (busyRef.current || draft.composing) return
    busyRef.current = true
    setBusy(true)
    setError('')
    try {
      if (saveDraft) await draft.flush()
      await action()
    } catch (failure) {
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
  }

  function onDialogOk() {
    const action = dialog
    setDialog(null)
    if (action === 'submit') {
      void run(async () => {
        const summary = await submitPractice(id)
        cache.setQueryData(practiceKey(id), (current: Attempt | undefined) =>
          current && ({ ...current, status: 'SUBMITTED', summary }))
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
  const correctLabel = correct && ('optionId' in correct
    ? question.content.options.find(option => option.id === correct.optionId)?.text ?? correct.optionId
    : correct.text)

  return (
    <Flex vertical gap={16}>
      <Flex wrap gap={8}>
        {(attempt.levelNames ?? []).map(level => <Tag key={level}>{level}</Tag>)}
        <Tag>Từ vựng</Tag>
        <Tag>Luyện tập</Tag>
      </Flex>
      <div ref={heading} tabIndex={-1}>
        <Typography.Title level={1} className="practice-prompt">Câu {question.position} / {attempt.questions.length}</Typography.Title>
      </div>
      <Progress percent={Math.round(confirmedCount / attempt.questions.length * 100)}
        aria-label={`Đã xác nhận ${confirmedCount} trên ${attempt.questions.length} câu`} showInfo={false} />
      <Typography.Text>{confirmedCount} / {attempt.questions.length} câu đã xác nhận</Typography.Text>
      <Card>
        <Flex vertical gap={16}>
          <QuestionRenderer content={question.content} value={draft.value} disabled={confirmed || busy}
            onChange={draft.change} onComposition={draft.compose} />
          {!confirmed && <>
            <div role="status" aria-live="polite">{saveLabels[draft.status]}</div>
            {draft.status === 'error' && <Alert type="error" title={draft.error}
              action={<Button disabled={blocked} onClick={() => void run(async () => undefined)}>Thử lưu lại</Button>} />}
            <Button type="primary" disabled={blocked || !draft.value.trim()} onClick={() => void run(confirm)}>
              Xác nhận đáp án
            </Button>
          </>}
          {feedback && <Alert
            type={feedback.gradingStatus === 'CORRECT' ? 'success' : 'info'}
            showIcon
            title={`${feedbackLabels[feedback.gradingStatus]} · ${feedback.earnedScore}/${feedback.maxScore} điểm`}
            description={<Flex vertical gap={4}>
              {correctLabel && <Typography.Text>Đáp án đúng: {correctLabel}</Typography.Text>}
              {feedback.explanation && <Typography.Text>{feedback.explanation}</Typography.Text>}
            </Flex>}
          />}
        </Flex>
      </Card>
      {error && <Alert type="error" title={error} />}
      <Flex justify="space-between" gap={12} wrap>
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
          <Button danger disabled={blocked} onClick={() => setDialog('cancel')}>Hủy bài</Button>
          <Button type="primary" disabled={blocked} onClick={() => setDialog('submit')}>Nộp bài</Button>
        </Flex>
      </Flex>
      <Modal open={dialog !== null} title={dialog === 'submit' ? 'Nộp bài luyện tập?' : 'Hủy bài luyện tập?'}
        okText={dialog === 'submit' ? 'Nộp bài' : 'Hủy bài'} cancelText="Quay lại"
        okButtonProps={{ danger: dialog === 'cancel', disabled: blocked }}
        onOk={onDialogOk} onCancel={() => setDialog(null)}>
        {dialog === 'submit'
          ? `Còn ${remaining} câu chưa xác nhận. Backend tính các câu này 0 điểm, kể cả khi đã lưu nháp.`
          : 'Bạn sẽ không thể tiếp tục bài luyện này sau khi hủy.'}
      </Modal>
    </Flex>
  )
}

export function PracticeResultPage() {
  const { attemptId = '' } = useParams()
  const attempt = useQuery(practiceQuery(attemptId))
  if (attempt.isPending) return <Skeleton active aria-label="Đang tải kết quả" />
  if (attempt.isError) return <AttemptError error={attempt.error} retry={() => void attempt.refetch()} />
  if (attempt.data.status === 'IN_PROGRESS') return <Navigate to={`/practice/${attemptId}`} replace />
  const summary = attempt.data.summary
  if (!summary) return <Empty description="Bài luyện tập chưa có kết quả." />
  return <Result status="success" title="Đã nộp bài luyện tập"
    subTitle={`${summary.earnedScore}/${summary.maxScore} điểm · ${summary.scorePercentage}% · ${summary.unanswered} câu chưa trả lời`}
    extra={<Link to="/">Về danh sách HSK</Link>} />
}
