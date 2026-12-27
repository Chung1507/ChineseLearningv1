import { useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import {
  Alert, Button, Card, Col, Collapse, Empty, Flex, Modal, Progress, Result, Row, Segmented, Skeleton,
  Statistic, Tag, Typography,
} from 'antd'
import { Link, useNavigate, useParams } from 'react-router'
import { ApiError } from '../../lib/api'
import { skillLabels, type Skill } from '../../lib/skills'
import { activePracticeKey, formatAnswer } from '../practice/practiceApi'
import { StrokeCanvas } from '../practice/StrokeCanvas'
import { resultQuery, retryAttempt, type Breakdown, type RetryMode, type Review } from './resultApi'

const typeLabels: Record<string, string> = {
  SINGLE_CHOICE: 'Trắc nghiệm', HANZI_INPUT: 'Nhập chữ Hán', PINYIN_INPUT: 'Nhập Pinyin',
  MULTIPLE_CHOICE: 'Chọn nhiều đáp án', TRUE_FALSE: 'Đúng/sai', FILL_IN_BLANK: 'Điền chỗ trống',
  MATCHING: 'Ghép cặp', WORD_ORDER: 'Sắp xếp từ', HANDWRITING: 'Viết tay', TRANSLATION: 'Dịch',
}
const filters = [
  { label: 'Tất cả', value: 'ALL' }, { label: 'Đúng', value: 'CORRECT' },
  { label: 'Sai', value: 'INCORRECT' }, { label: 'Đúng một phần', value: 'PARTIALLY_CORRECT' },
  { label: 'Chưa trả lời / xác nhận', value: 'UNANSWERED' },
] as const
type Filter = typeof filters[number]['value']
const dateFormat = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })

function statusLabel(question: Review) {
  switch (question.gradingStatus) {
    case 'CORRECT': return 'Đúng'
    case 'INCORRECT': return 'Sai'
    case 'PARTIALLY_CORRECT': return 'Đúng một phần'
    default: return question.userAnswer && !question.confirmed ? 'Nháp chưa xác nhận' : 'Chưa trả lời'
  }
}

function BreakdownCard({ title, rows, types = false }: { title: string; rows: Breakdown[]; types?: boolean }) {
  return <Card title={title}>
    {rows.length ? <Flex vertical gap={12}>
      {rows.map(row => <div key={row.id}>
        <Flex wrap justify="space-between" gap={8}>
          <Typography.Text strong>{types ? typeLabels[row.label] ?? row.label : row.label}</Typography.Text>
          <Typography.Text>{row.questionCount} câu · {row.earnedScore}/{row.maxScore} điểm</Typography.Text>
        </Flex>
        {row.gradedCount === 0 ? <Typography.Text type="secondary">Chưa có đáp án được chấm</Typography.Text>
          : <Progress percent={row.scorePercentage} aria-label={types ? typeLabels[row.label] : row.label} />}
      </div>)}
    </Flex> : <Empty description="Chưa có dữ liệu cho mục này." image={Empty.PRESENTED_IMAGE_SIMPLE} />}
  </Card>
}

export function ResultPage() {
  const { attemptId = '' } = useParams()
  const query = useQuery(resultQuery(attemptId))
  const navigate = useNavigate()
  const cache = useQueryClient()
  const [filter, setFilter] = useState<Filter>('ALL')
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)
  const [failure, setFailure] = useState('')
  const [active, setActive] = useState<string>()
  const [scopeChange, setScopeChange] = useState<{ mode: RetryMode; unavailable: string[]; count: number }>()

  async function retry(mode: RetryMode, accepted?: string[]) {
    if (busyRef.current) return
    busyRef.current = true
    setBusy(true)
    setFailure('')
    setActive(undefined)
    setScopeChange(undefined)
    try {
      const attempt = await retryAttempt(attemptId, mode, accepted)
      void cache.invalidateQueries({ queryKey: activePracticeKey })
      navigate(`/practice/${attempt.attemptId}`)
    } catch (error) {
      if (error instanceof ApiError && error.problem.code === 'RETRY_SCOPE_CHANGED'
        && error.problem.unavailableQuestionIds && error.problem.availableCount) {
        setScopeChange({ mode, unavailable: error.problem.unavailableQuestionIds, count: error.problem.availableCount })
      } else {
        setFailure(error instanceof Error ? error.message : 'Không thể tạo bài luyện lại.')
        if (error instanceof ApiError && ['ACTIVE_ATTEMPT_EXISTS', 'ACTIVE_ATTEMPT_LIMIT'].includes(error.problem.code ?? '')) {
          setActive(error.problem.attemptId)
        }
      }
    } finally {
      busyRef.current = false
      setBusy(false)
    }
  }

  if (query.isPending) return <Skeleton active aria-label="Đang tải kết quả" />
  if (query.isError) {
    const notReady = query.error instanceof ApiError && query.error.problem.code === 'RESULT_NOT_READY'
    return <Result status="warning" title={notReady ? 'Bài luyện chưa có kết quả' : 'Không thể xem kết quả'}
      subTitle={query.error.message}
      extra={<Flex justify="center" gap={12} wrap>
        <Link to="/">Về trang chủ</Link>
        {notReady ? <Link to={`/practice/${attemptId}`}>Quay lại bài luyện</Link>
          : <Button onClick={() => void query.refetch()}>Thử lại</Button>}
      </Flex>} />
  }

  const report = query.data
  const visible = report.questions.filter(question => filter === 'ALL' || question.gradingStatus === filter)
  const lessons = report.byLesson.map(lesson => lesson.label)
  return <Flex vertical gap={16} className="result-page">
    <Typography.Title level={1}>{report.mode === 'TEST' ? 'Kết quả kiểm tra' : 'Kết quả luyện tập'}</Typography.Title>
    <Card className="score-card">
      <Flex vertical gap={12}>
        <Flex wrap gap={8}>
          <Tag>{report.mode === 'PRACTICE' ? 'Luyện tập' : 'Kiểm tra'}</Tag>
          {report.status === 'EXPIRED' && <Tag color="warning">Hết giờ</Tag>}
          {report.knowledgeGroups.map(group => <Tag key={group}>{skillLabels[group as Skill] ?? group}</Tag>)}
          {report.levelNames.map(level => <Tag key={level}>{level}</Tag>)}
        </Flex>
        {!!lessons.length && <Typography.Text>Bài học · {lessons.join(', ')}</Typography.Text>}
        <Row gutter={[16, 12]}>
          <Col xs={12} sm={8}><Statistic title="Điểm" value={report.earnedScore} suffix={`/ ${report.maxScore}`} /></Col>
          <Col xs={12} sm={8}><Statistic title="Tỷ lệ điểm" value={report.scorePercentage} suffix="%" /></Col>
          <Col xs={12} sm={8}><Statistic title="Tổng số câu" value={report.questionCount} /></Col>
        </Row>
        <Progress percent={report.scorePercentage} showInfo={false} aria-label="Tỷ lệ điểm" />
        <Row gutter={[16, 12]}>
          <Col xs={12} sm={6}><Statistic title="Đúng" value={report.correct} /></Col>
          <Col xs={12} sm={6}><Statistic title="Sai" value={report.incorrect} /></Col>
          <Col xs={12} sm={6}><Statistic title="Đúng một phần" value={report.partiallyCorrect} /></Col>
          <Col xs={12} sm={6}><Statistic title="Chưa trả lời / xác nhận" value={report.unanswered} /></Col>
        </Row>
        <Typography.Text type="secondary">Tạo {dateFormat.format(new Date(report.startedAt))} · {report.status === 'EXPIRED' ? 'Hết giờ' : 'Nộp'} {dateFormat.format(new Date(report.finishedAt))}</Typography.Text>
        <Typography.Text type="secondary">
          Thời gian làm bài {Math.floor(report.elapsedSeconds / 60)} phút {report.elapsedSeconds % 60} giây
        </Typography.Text>
      </Flex>
    </Card>
    <Flex gap={12} align="center" wrap>
      <Button type="primary" disabled={busy || report.incorrect + report.partiallyCorrect === 0} onClick={() => void retry('INCORRECT_ONLY')}>
        Luyện lại câu sai
      </Button>
      <Button disabled={busy} onClick={() => void retry('ALL_QUESTIONS')}>Làm lại toàn bộ đề</Button>
      <Link to="/">Về trang chủ</Link>
      {busy && <Typography.Text role="status">Đang tạo bài luyện lại…</Typography.Text>}
    </Flex>
    {failure && <Alert type="error" title={failure}
      action={active && <Link to={`/practice/${active}`}>Mở bài đang làm</Link>} />}
    {!!report.bySkill?.length && <BreakdownCard title="Theo nhóm kiến thức"
      rows={report.bySkill.map(row => ({ ...row, label: skillLabels[row.label as Skill] ?? row.label }))} />}
    <Row gutter={[16, 16]}>
      <Col xs={24} md={12}><BreakdownCard title="Theo loại câu hỏi" rows={report.byType} types /></Col>
      <Col xs={24} md={12}><BreakdownCard title="Theo bài học" rows={report.byLesson} /></Col>
    </Row>
    {!!report.byItem.length && <BreakdownCard title="Theo mục kiến thức" rows={report.byItem} />}
    <Card title="Mục kiến thức cần ôn tập">
      {report.recommendations.length ? <Flex vertical gap={12}>
        {report.recommendations.map(({ item, reason }) => <Flex key={item.id} vertical gap={2}>
          <Typography.Text strong>
            {item.hanzi && <span lang="zh-Hans" className="hanzi">{item.hanzi} </span>}
            {[item.pinyin, item.meaningVi].filter(Boolean).join(' · ')}
          </Typography.Text>
          <Typography.Text type="secondary">{reason}</Typography.Text>
        </Flex>)}
      </Flex> : <Empty description="Chưa có mục kiến thức liên quan đến câu cần luyện lại." image={Empty.PRESENTED_IMAGE_SIMPLE} />}
    </Card>
    <Card title="Xem lại câu hỏi">
      <Flex vertical gap={12}>
        <Segmented<Filter> aria-label="Lọc câu hỏi" value={filter} onChange={setFilter} options={filters.map(option => ({ ...option }))}
          vertical={false} className="result-filters" />
        {visible.length ? <Collapse items={visible.map(question => ({
          key: question.questionId,
          label: <Flex wrap gap={8} align="center">
            <Typography.Text strong>Câu {question.position}</Typography.Text>
            <Tag>{statusLabel(question)}</Tag>
            <Typography.Text>{question.earnedScore}/{question.maxScore} điểm</Typography.Text>
          </Flex>,
          children: <Flex vertical gap={8}>
            <Typography.Text strong>{typeLabels[question.content.type]} · {question.content.text}</Typography.Text>
            {!!question.content.options.length && <ul>{question.content.options.map(option => <li key={option.id}>{option.text}</li>)}</ul>}
            <Typography.Text>Đáp án của bạn: {formatAnswer(question.userAnswer, question.content)}</Typography.Text>
            <Typography.Text>Đáp án đúng: {formatAnswer(question.correctAnswer, question.content)}</Typography.Text>
            {question.userAnswer && 'strokes' in question.userAnswer && <StrokeCanvas strokes={question.userAnswer.strokes} disabled />}
            {'strokes' in question.correctAnswer && <StrokeCanvas strokes={question.correctAnswer.strokes} disabled />}
            {question.content.passage && <Typography.Paragraph>{question.content.passage}</Typography.Paragraph>}
            {question.explanation && <Typography.Text>Giải thích: {question.explanation}</Typography.Text>}
            {!!question.items.length && <Typography.Text type="secondary">
              Mục liên quan: {question.items.map(item => item.hanzi ?? item.meaningVi).join(', ')}
            </Typography.Text>}
          </Flex>,
        }))} /> : <Empty description="Không có câu hỏi trong bộ lọc này." image={Empty.PRESENTED_IMAGE_SIMPLE} />}
      </Flex>
    </Card>
    <Modal open={Boolean(scopeChange)} title="Phạm vi luyện lại đã thay đổi" okText="Luyện các câu còn khả dụng"
      cancelText="Quay lại" onCancel={() => setScopeChange(undefined)}
      onOk={() => { if (scopeChange) void retry(scopeChange.mode, scopeChange.unavailable) }}>
      {scopeChange && <p>{scopeChange.unavailable.length} câu không còn khả dụng. Tạo bài mới với {scopeChange.count} câu còn lại?</p>}
    </Modal>
  </Flex>
}

