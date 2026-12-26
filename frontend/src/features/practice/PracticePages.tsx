import { useEffect, useRef, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, Checkbox, Flex, InputNumber, Radio, Result, Spin, Tag, Typography } from 'antd'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { ApiError, apiRequest } from '../../lib/api'
import { initializeGuestSession } from '../../lib/guestSession'
import { skillLabels, skills, type Skill } from '../../lib/skills'
import { levelsQuery } from '../knowledge/knowledgeApi'
import { mandarinVoice } from './listeningVoice'

type Scope = { levelIds: string[]; lessonIds: string[]; itemIds: string[] }
type Mode = 'PRACTICE' | 'TEST'
type Preview = { availableCount: number; sufficient: boolean; groups: {
  skill: Skill; requestedCount: number; availableCount: number
}[] }
type CreatedAttempt = { attemptId: string }
type Configuration = {
  scope: Scope; questionCount: number; mode: Mode; skills: Skill[]
  durationMinutes: number | null; allocation: Partial<Record<Skill, number>> | null; browserMandarin: boolean
}

const presets = [10, 20, 30, 50, 100]

async function sendConfiguration<T>(path: string, config: Configuration, signal?: AbortSignal): Promise<T> {
  const session = await initializeGuestSession()
  const response = await apiRequest(path, signal, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', [session.csrfHeaderName]: session.csrfToken },
    body: JSON.stringify(config),
  })
  return response.json()
}

export function PracticeConfigurationPage({ scope, labels }: {
  scope: Scope
  labels: { levels: string[]; lessons: string[]; items: string[] }
}) {
  const navigate = useNavigate()
  const [search] = useSearchParams()
  const [mode, setMode] = useState<Mode>(search.get('mode') === 'TEST' ? 'TEST' : 'PRACTICE')
  const [groups, setGroups] = useState<Skill[]>(() => {
    const selected = skills.find(skill => skill === search.get('skill'))
    return [selected ?? 'VOCABULARY']
  })
  const [selection, setSelection] = useState<number | 'custom'>(20)
  const [customCount, setCustomCount] = useState<number | null>(null)
  const [browserMandarin, setBrowserMandarin] = useState(() => !!mandarinVoice())
  useEffect(() => {
    if (!('speechSynthesis' in window)) return
    const update = () => setBrowserMandarin(!!mandarinVoice())
    window.speechSynthesis.addEventListener('voiceschanged', update)
    update()
    return () => window.speechSynthesis.removeEventListener('voiceschanged', update)
  }, [])
  const [timed, setTimed] = useState(false)
  const [minutes, setMinutes] = useState<number | null>(20)
  const [manual, setManual] = useState(false)
  const [amounts, setAmounts] = useState<Partial<Record<Skill, number>>>({})
  const [creating, setCreating] = useState(false)
  const [creationError, setCreationError] = useState<string>()
  const [activeAttemptId, setActiveAttemptId] = useState<string>()
  const creatingRef = useRef(false)
  const hasSelection = scope.levelIds.length + scope.lessonIds.length + scope.itemIds.length > 0
  const levels = useQuery({ ...levelsQuery, enabled: !hasSelection })
  const effectiveScope = hasSelection ? scope : { ...scope, levelIds: levels.data?.map(level => level.id) ?? [] }
  const hasScope = hasSelection || effectiveScope.levelIds.length > 0
  const count = selection === 'custom' ? customCount : selection
  const validCount = count !== null && Number.isInteger(count) && count >= 1 && count <= 200
  const durationMinutes = mode === 'TEST' && timed ? minutes : null
  const validTime = mode !== 'TEST' || !timed || (minutes !== null && Number.isInteger(minutes) && minutes >= 1 && minutes <= 180)
  const allocation = manual ? Object.fromEntries(groups.map(skill => [skill, amounts[skill] ?? 0])) : null
  const validAllocation = !allocation || (Object.values(allocation).every(amount => Number.isInteger(amount) && amount >= 1)
    && Object.values(allocation).reduce((sum, amount) => sum + amount, 0) === count)
  const canPreview = hasScope && validCount && groups.length > 0 && (count ?? 0) >= groups.length && validTime && validAllocation
  const config: Configuration = { scope: effectiveScope, questionCount: count ?? 1, mode,
    skills: groups, durationMinutes, allocation, browserMandarin }
  const preview = useQuery({
    queryKey: ['practice-availability', config],
    queryFn: ({ signal }) => sendConfiguration<Preview>('/attempts/preview', config, signal),
    enabled: canPreview,
    staleTime: 0,
  })
  const canStart = canPreview && preview.data?.sufficient && !preview.isError && !preview.isFetching

  async function start() {
    if (creatingRef.current || !canStart) return
    creatingRef.current = true
    setCreating(true)
    setCreationError(undefined)
    setActiveAttemptId(undefined)
    try {
      const attempt = await sendConfiguration<CreatedAttempt>('/attempts', config)
      navigate(`/practice/${attempt.attemptId}`)
    } catch (error) {
      setCreationError(error instanceof Error ? error.message : 'Không thể tạo bài.')
      if (error instanceof ApiError && ['ACTIVE_ATTEMPT_EXISTS', 'ACTIVE_ATTEMPT_LIMIT'].includes(error.problem.code ?? '')) {
        setActiveAttemptId(error.problem.attemptId)
      }
      if (error instanceof ApiError && error.problem.code === 'INSUFFICIENT_QUESTIONS') void preview.refetch()
    } finally {
      creatingRef.current = false
      setCreating(false)
    }
  }

  if (!hasSelection && levels.isPending) return <Spin aria-label="Đang tải cấp độ HSK" />
  if (!hasScope) return <Result title={levels.error?.message ?? 'Chưa có cấp độ HSK'}
    extra={<Link to="/">Về trang chủ</Link>} />

  return <section className="configuration-page">
    <Link className="back-link" to="/#hsk"><span aria-hidden="true">← </span>Chọn kiến thức</Link>
    <Typography.Title level={1}>{mode === 'TEST' ? 'Cấu hình kiểm tra' : 'Cấu hình luyện tập'}</Typography.Title>
    <Card>
      <Flex vertical gap={16}>
        <Flex vertical gap={4} aria-label="Phạm vi kiến thức">
          {!hasSelection && <Tag>Tất cả cấp độ HSK</Tag>}
          {!!labels.levels.length && <Typography.Text>Cấp độ · {labels.levels.join(', ')}</Typography.Text>}
          {!!labels.lessons.length && <Typography.Text>Bài học · {labels.lessons.join(', ')}</Typography.Text>}
          {!!labels.items.length && <Typography.Text>Mục kiến thức · {labels.items.join(', ')}</Typography.Text>}
        </Flex>
        <Radio.Group aria-label="Chế độ" buttonStyle="solid" value={mode} onChange={event => setMode(event.target.value)}>
          <Radio.Button value="PRACTICE">Luyện tập</Radio.Button>
          <Radio.Button value="TEST">Kiểm tra</Radio.Button>
        </Radio.Group>
        {mode === 'TEST' && <Flex wrap gap={12} align="center">
          <Checkbox checked={timed} onChange={event => setTimed(event.target.checked)}>Giới hạn thời gian</Checkbox>
          {timed && <InputNumber aria-label="Thời gian kiểm tra, phút" min={1} max={180} precision={0}
            value={minutes} onChange={setMinutes} suffix="phút" />}
        </Flex>}
        {!validTime && <Alert type="warning" title="Nhập thời gian từ 1 đến 180 phút." />}
        <h2 className="form-heading" id="skill-options">Nhóm kiến thức</h2>
        <Checkbox.Group className="skill-options" aria-labelledby="skill-options" value={groups}
          options={skills.map(skill => ({ value: skill, label: skillLabels[skill] }))} onChange={setGroups} />
        <h2 className="form-heading" id="question-count">Số câu hỏi</h2>
        <Radio.Group className="count-options" aria-labelledby="question-count" value={selection} onChange={event => setSelection(event.target.value)}>
          <Flex wrap gap={8}>
            {presets.map(preset => <Radio.Button key={preset} value={preset}>{preset} câu</Radio.Button>)}
            <Radio.Button value="custom">Tùy chỉnh</Radio.Button>
          </Flex>
        </Radio.Group>
        {selection === 'custom' && <InputNumber aria-label="Nhập số câu tùy chỉnh" min={1} max={200}
          value={customCount} onChange={setCustomCount} placeholder="1–200 câu" />}
        <Radio.Group aria-label="Phân bổ số câu" value={manual} onChange={event => setManual(event.target.value)}>
          <Radio value={false}>Chia đều tự động</Radio>
          <Radio value={true}>Phân bổ thủ công</Radio>
        </Radio.Group>
        {manual && groups.map(skill => <Flex key={skill} gap={8} align="center">
          <Typography.Text>{skillLabels[skill]}</Typography.Text>
          <InputNumber aria-label={`Số câu ${skillLabels[skill]}`} min={1} max={200} precision={0}
            value={amounts[skill] ?? null} onChange={amount => setAmounts(current => ({ ...current, [skill]: amount ?? undefined }))} />
        </Flex>)}
        {!groups.length && <Alert type="warning" title="Chọn ít nhất một nhóm kiến thức." />}
        {count !== null && (!validCount || count < groups.length) &&
          <Alert type="warning" title="Nhập số nguyên từ 1 đến 200 và dành ít nhất một câu cho mỗi nhóm." />}
        {manual && !validAllocation && <Alert type="warning" title="Tổng phân bổ phải bằng số câu đã chọn và mỗi nhóm cần ít nhất một câu." />}
        {preview.isFetching && <Spin aria-label="Đang kiểm tra ngân hàng câu hỏi" />}
        {preview.isError && <Alert type="error" title={preview.error.message}
          action={<Button onClick={() => void preview.refetch()}>Thử lại</Button>} />}
        {canPreview && preview.data && <>
          <Typography.Text strong>{preview.data.availableCount} câu khả dụng</Typography.Text>
          {preview.data.groups.map(group => <Typography.Text key={group.skill}
            type={group.availableCount < group.requestedCount ? 'danger' : undefined}>
            {skillLabels[group.skill]} · Cần {group.requestedCount} · Có {group.availableCount}
          </Typography.Text>)}
          {!preview.data.sufficient && <Alert type="warning" title="Thiếu câu cho cấu hình này. Hãy đổi số câu, nhóm hoặc phạm vi." />}
        </>}
        {creationError && <Alert type="error" title={creationError}
          action={activeAttemptId && <Link to={`/practice/${activeAttemptId}`}>Mở bài đang làm</Link>} />}
        <Button type="primary" loading={creating} disabled={!canStart || creating} onClick={() => void start()}>
          {mode === 'TEST' ? 'Bắt đầu kiểm tra' : 'Bắt đầu luyện tập'}
        </Button>
      </Flex>
    </Card>
  </section>
}
