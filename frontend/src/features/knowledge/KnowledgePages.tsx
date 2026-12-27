import { useDeferredValue, useState, type ReactNode } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, Checkbox, Col, Empty, Flex, Input, Radio, Row, Skeleton, Typography } from 'antd'
import { Link, useParams } from 'react-router'
import { lessonQuery, lessonsQuery, levelsQuery, knowledgeItemsQuery, type ItemKind } from './knowledgeApi'

const { Title, Text } = Typography

function normalizeLessonSearch(value: string) {
  return value.toLocaleLowerCase('vi').normalize('NFD').replace(/\p{M}/gu, '').replaceAll('đ', 'd')
}

function QueryContent({
  pending, error, retry, children,
}: {
  pending: boolean
  error: Error | null
  retry: () => void
  children: ReactNode
}) {
  if (pending) {
    return <div role="status" aria-label="Đang tải"><Skeleton active /></div>
  }
  if (error) {
    return (
      <Alert
        type="error"
        showIcon
        title={error.message}
        action={<Button size="small" onClick={retry}>Thử lại</Button>}
      />
    )
  }
  return children
}

export function LevelsPage({ selectedIds, setSelected }: {
  selectedIds: Pick<ReadonlySet<string>, 'has'>
  setSelected: (id: string, checked: boolean, label: string) => void
}) {
  const levels = useQuery(levelsQuery)

  return (
    <>
      <div className="section-heading">
        <h2 id="hsk-heading">Học theo cấp độ HSK</h2>
      </div>
      <QueryContent pending={levels.isPending} error={levels.error} retry={levels.refetch}>
        {levels.data?.length ? (
          <ul className="hsk-levels">
            {levels.data.map(level => (
              <li key={level.id} className="hsk-level" data-selected={selectedIds.has(level.id)}>
                <Link className="hsk-level-link" to={`/levels/${level.id}/lessons`}>
                  <strong>{level.name}</strong>
                  <span>Xem bài học <span aria-hidden="true">→</span></span>
                </Link>
                <Checkbox checked={selectedIds.has(level.id)} aria-label={`Chọn ${level.name} để luyện tập`}
                  onChange={event => setSelected(level.id, event.target.checked, level.name)}>
                  Chọn để luyện tập
                </Checkbox>
              </li>
            ))}
          </ul>
        ) : <Empty description="Chưa có cấp độ HSK." />}
      </QueryContent>
    </>
  )
}

export function LessonsPage({
  selectedIds, setSelected,
}: {
  selectedIds: Pick<ReadonlySet<string>, 'has'>
  setSelected: (id: string, checked: boolean, label: string) => void
}) {
  const { levelId = '' } = useParams()
  const levels = useQuery(levelsQuery)
  const lessons = useQuery(lessonsQuery(levelId))
  const level = levels.data?.find(level => level.id === levelId)
  const [search, setSearch] = useState({ levelId, text: '' })
  const filter = search.levelId === levelId ? search.text : ''
  const keyword = normalizeLessonSearch(filter.trim())
  const allLessons = lessons.data ?? []
  const visibleLessons = allLessons.filter(lesson =>
    normalizeLessonSearch(`Bài ${lesson.lessonNo} ${lesson.title}`).includes(keyword))

  return (
    <section className="hsk-lessons">
      <Link className="back-link" to="/#hsk"><span aria-hidden="true">← </span>Tất cả cấp độ</Link>
      <header className="hsk-lessons-header">
        <Title level={1}>{level ? `Bài học ${level.name}` : 'Bài học'}</Title>
        {lessons.data && <p>{allLessons.length} bài học</p>}
        {level && <Flex className="hsk-study-links" wrap gap={8}>
          <Link className="action-link hero-secondary" to={`/hsk/${level.levelNo}/skills`}>Chữ Hán</Link>
        </Flex>}
        <span aria-hidden="true" lang="zh-Hans">学</span>
      </header>
      <QueryContent pending={lessons.isPending} error={lessons.error} retry={lessons.refetch}>
        {allLessons.length ? (
          <>
            <Input className="hsk-lesson-search" aria-label="Tìm bài học" placeholder="Tìm theo số bài hoặc tên bài"
              allowClear value={filter} onChange={event => setSearch({ levelId, text: event.target.value })} />
            {visibleLessons.length ? (
              <ol className="hsk-lesson-list">
                {visibleLessons.map(lesson => (
                  <li key={lesson.id} className="hsk-lesson" data-selected={selectedIds.has(lesson.id)}>
                    <Link className="hsk-lesson-link" to={`/lessons/${lesson.id}`}>
                      <span className="hsk-lesson-number">Bài {lesson.lessonNo}</span>
                      <strong>{lesson.title}</strong>
                      <span aria-hidden="true" className="hsk-lesson-arrow">→</span>
                    </Link>
                    <Checkbox checked={selectedIds.has(lesson.id)}
                      onChange={event => setSelected(lesson.id, event.target.checked, lesson.title)}
                      aria-label={`Chọn bài ${lesson.lessonNo} để luyện tập`}>
                      Luyện tập
                    </Checkbox>
                  </li>
                ))}
              </ol>
            ) : <Empty description="Không tìm thấy bài học phù hợp." />}
          </>
        ) : <Empty description="Chưa có bài học ở cấp độ này." />}
      </QueryContent>
    </section>
  )
}

export function KnowledgeItemsPage({
  selectedIds, setSelected, clearSelection,
}: {
  selectedIds: Pick<ReadonlySet<string>, 'has' | 'size'>
  setSelected: (items: [string, string][], checked: boolean) => void
  clearSelection: () => void
}) {
  const { lessonId = '' } = useParams()
  const [input, setInput] = useState('')
  const [kind, setKind] = useState<ItemKind>('VOCABULARY')
  const grammar = kind === 'GRAMMAR'
  const keyword = useDeferredValue(input.trim())
  const lesson = useQuery(lessonQuery(lessonId))
  const vocabulary = useQuery(knowledgeItemsQuery(lessonId, keyword, kind))
  const words = vocabulary.data ?? []
  const selectedVisible = words.filter(word => selectedIds.has(word.id)).length
  const pending = vocabulary.isPending || keyword !== input.trim()

  return (
    <>
      <Link className="back-link" to={lesson.data ? `/levels/${lesson.data.levelId}/lessons` : '/#hsk'}>
        <span aria-hidden="true">← </span>
        {lesson.data ? 'Danh sách bài học' : 'Tất cả cấp độ'}
      </Link>
      <QueryContent pending={lesson.isPending} error={lesson.error} retry={lesson.refetch}>
        {lesson.data && (
          <>
            <Title level={1}>{grammar ? 'Ngữ pháp' : 'Từ vựng'}</Title>
            <Title level={2} className="lesson-title">Bài {lesson.data.lessonNo} · {lesson.data.title}</Title>
            <div className="knowledge-tools">
              <Radio.Group buttonStyle="solid" aria-label="Loại mục kiến thức" value={kind}
                onChange={event => { setKind(event.target.value); setInput('') }}>
                <Radio.Button value="VOCABULARY">Từ vựng</Radio.Button>
                <Radio.Button value="GRAMMAR">Ngữ pháp</Radio.Button>
              </Radio.Group>
              <Input
                aria-label={grammar ? 'Tìm ngữ pháp' : 'Tìm từ vựng'}
                placeholder={grammar ? 'Tìm theo mẫu ngữ pháp hoặc nghĩa tiếng Việt' : 'Tìm theo chữ Hán, Pinyin hoặc nghĩa tiếng Việt'}
                allowClear
                value={input}
                onChange={event => setInput(event.target.value)}
              />
            </div>
            <Flex gap={12} wrap align="center" justify="space-between" className="selection-tools">
              <Checkbox
                disabled={pending || !words.length || vocabulary.isError}
                checked={words.length > 0 && selectedVisible === words.length}
                indeterminate={selectedVisible > 0 && selectedVisible < words.length}
                onChange={event => setSelected(words.map(word => [word.id, word.hanzi ?? word.grammarPattern ?? '']), event.target.checked)}
              >
                Chọn tất cả kết quả
              </Checkbox>
              <Button size="small" disabled={!selectedIds.size} onClick={clearSelection}>
                Bỏ chọn toàn bộ mục
              </Button>
            </Flex>
            <QueryContent pending={pending} error={vocabulary.error} retry={vocabulary.refetch}>
              {words.length ? (
                <Row gutter={[12, 12]}>
                  {words.map(word => (
                    <Col key={word.id} xs={24} sm={12} lg={8}>
                      <Card size="small" className="word-card" data-selected={selectedIds.has(word.id)}>
                        <Checkbox
                          checked={selectedIds.has(word.id)}
                          onChange={event => setSelected([[word.id, word.hanzi ?? word.grammarPattern ?? '']], event.target.checked)}
                        >
                          <Flex vertical gap={2}>
                            <Text strong lang="zh-Hans" className="hanzi">{word.hanzi ?? word.grammarPattern}</Text>
                            <Text type="secondary">{word.pinyin}</Text>
                            <Text>{word.meaningVi}</Text>
                          </Flex>
                        </Checkbox>
                      </Card>
                    </Col>
                  ))}
                </Row>
              ) : <Empty description={keyword ? 'Không tìm thấy mục phù hợp.' : 'Bài học chưa có mục thuộc nhóm này.'} />}
            </QueryContent>
          </>
        )}
      </QueryContent>
    </>
  )
}
