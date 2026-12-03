import { useDeferredValue, useState, type ReactNode } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, Checkbox, Col, Empty, Flex, Input, Row, Skeleton, Typography } from 'antd'
import { Link, useParams } from 'react-router'
import { lessonQuery, lessonsQuery, levelsQuery, vocabularyQuery } from './knowledgeApi'

const { Title, Text } = Typography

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
      <Title level={1}>Chọn cấp độ HSK</Title>
      <QueryContent pending={levels.isPending} error={levels.error} retry={levels.refetch}>
        {levels.data?.length ? (
          <Row gutter={[16, 16]}>
            {levels.data.map(level => (
              <Col key={level.id} xs={24} sm={12} lg={8}>
                <Card title={level.name}>
                  <Flex wrap gap={16} align="center">
                    <Checkbox checked={selectedIds.has(level.id)}
                      onChange={event => setSelected(level.id, event.target.checked, level.name)}>
                      Chọn {level.name}
                    </Checkbox>
                    <Link to={`/levels/${level.id}/lessons`}>Xem bài học</Link>
                  </Flex>
                </Card>
              </Col>
            ))}
          </Row>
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
  const levelName = levels.data?.find(level => level.id === levelId)?.name

  return (
    <>
      <Link to="/">Tất cả cấp độ</Link>
      <Title level={1}>{levelName ? `Bài học ${levelName}` : 'Bài học'}</Title>
      <QueryContent pending={lessons.isPending} error={lessons.error} retry={lessons.refetch}>
        {lessons.data?.length ? (
          <Row gutter={[16, 16]}>
            {lessons.data.map(lesson => (
              <Col key={lesson.id} xs={24} sm={12}>
                <Card>
                  <Flex vertical gap={12}>
                    <Text type="secondary">Bài {lesson.lessonNo}</Text>
                    <Title level={3} className="card-title">{lesson.title}</Title>
                    <Flex wrap gap={16} align="center">
                      <Checkbox
                        checked={selectedIds.has(lesson.id)}
                        onChange={event => setSelected(lesson.id, event.target.checked, lesson.title)}
                        aria-label={`Chọn bài ${lesson.title}`}
                      >
                        Chọn bài
                      </Checkbox>
                      <Link to={`/lessons/${lesson.id}`}>Xem từ vựng</Link>
                    </Flex>
                  </Flex>
                </Card>
              </Col>
            ))}
          </Row>
        ) : <Empty description="Chưa có bài học ở cấp độ này." />}
      </QueryContent>
    </>
  )
}

export function VocabularyPage({
  selectedIds, setSelected, clearSelection,
}: {
  selectedIds: Pick<ReadonlySet<string>, 'has' | 'size'>
  setSelected: (items: [string, string][], checked: boolean) => void
  clearSelection: () => void
}) {
  const { lessonId = '' } = useParams()
  const [input, setInput] = useState('')
  const keyword = useDeferredValue(input.trim())
  const lesson = useQuery(lessonQuery(lessonId))
  const vocabulary = useQuery(vocabularyQuery(lessonId, keyword))
  const words = vocabulary.data ?? []
  const selectedVisible = words.filter(word => selectedIds.has(word.id)).length
  const pending = vocabulary.isPending || keyword !== input.trim()

  return (
    <>
      <Link to={lesson.data ? `/levels/${lesson.data.levelId}/lessons` : '/'}>
        {lesson.data ? 'Danh sách bài học' : 'Tất cả cấp độ'}
      </Link>
      <QueryContent pending={lesson.isPending} error={lesson.error} retry={lesson.refetch}>
        {lesson.data && (
          <>
            <Title level={1}>Từ vựng</Title>
            <Title level={2} className="lesson-title">Bài {lesson.data.lessonNo} · {lesson.data.title}</Title>
            <Input
              aria-label="Tìm từ vựng"
              placeholder="Tìm theo chữ Hán, Pinyin hoặc nghĩa tiếng Việt"
              allowClear
              value={input}
              onChange={event => setInput(event.target.value)}
            />
            <Flex gap={12} wrap align="center" justify="space-between" className="selection-tools">
              <Checkbox
                disabled={pending || !words.length || vocabulary.isError}
                checked={words.length > 0 && selectedVisible === words.length}
                indeterminate={selectedVisible > 0 && selectedVisible < words.length}
                onChange={event => setSelected(words.map(word => [word.id, word.hanzi]), event.target.checked)}
              >
                Chọn tất cả kết quả
              </Checkbox>
              <Button size="small" disabled={!selectedIds.size} onClick={clearSelection}>
                Bỏ chọn toàn bộ từ vựng
              </Button>
            </Flex>
            <QueryContent pending={pending} error={vocabulary.error} retry={vocabulary.refetch}>
              {words.length ? (
                <Row gutter={[12, 12]}>
                  {words.map(word => (
                    <Col key={word.id} xs={24} sm={12} lg={8}>
                      <Card size="small" className="word-card">
                        <Checkbox
                          checked={selectedIds.has(word.id)}
                          onChange={event => setSelected([[word.id, word.hanzi]], event.target.checked)}
                        >
                          <Flex vertical gap={2}>
                            <Text strong lang="zh-Hans" className="hanzi">{word.hanzi}</Text>
                            <Text type="secondary">{word.pinyin}</Text>
                            <Text>{word.meaningVi}</Text>
                          </Flex>
                        </Checkbox>
                      </Card>
                    </Col>
                  ))}
                </Row>
              ) : <Empty description={keyword ? 'Không tìm thấy từ vựng phù hợp.' : 'Bài học chưa có từ vựng.'} />}
            </QueryContent>
          </>
        )}
      </QueryContent>
    </>
  )
}
