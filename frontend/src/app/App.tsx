import { useState } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { ConfigProvider, Flex, Result, Tag } from 'antd'
import { BrowserRouter, Link, Route, Routes } from 'react-router'
import { LessonsPage, LevelsPage, VocabularyPage } from '../features/knowledge/KnowledgePages'
import { PracticeConfigurationPage, PracticePlaceholder } from '../features/practice/PracticePages'

const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false, staleTime: 30_000 } } })

function updateSelection(current: ReadonlyMap<string, string>, entries: [string, string][], checked: boolean) {
  const next = new Map(current)
  for (const [id, label] of entries) {
    if (checked) next.set(id, label)
    else next.delete(id)
  }
  return next
}

export default function App() {
  const [levelIds, setLevelIds] = useState<ReadonlyMap<string, string>>(new Map())
  const [lessonIds, setLessonIds] = useState<ReadonlyMap<string, string>>(new Map())
  const [itemIds, setItemIds] = useState<ReadonlyMap<string, string>>(new Map())

  return (
    <ConfigProvider theme={{ token: { colorPrimary: '#a53b27', borderRadius: 10 } }}>
      <QueryClientProvider client={queryClient}>
        <BrowserRouter>
          <header className="site-header">
            <Flex className="page-width header-content" wrap gap={12} align="center" justify="space-between">
              <Link className="brand" to="/">ChineseLearning</Link>
              <Flex wrap gap={8} aria-live="polite">
                <Tag>{levelIds.size} cấp độ đã chọn</Tag>
                <Tag>{lessonIds.size} bài đã chọn</Tag>
                <Tag>{itemIds.size} từ đã chọn</Tag>
                {(levelIds.size + lessonIds.size + itemIds.size > 0) &&
                  <Link to="/practice/configure">Cấu hình luyện tập</Link>}
              </Flex>
            </Flex>
          </header>
          <main className="page-width page-content">
            <Routes>
              <Route path="/" element={<LevelsPage selectedIds={levelIds}
                setSelected={(id, checked, label) => setLevelIds(current => updateSelection(current, [[id, label]], checked))} />} />
              <Route path="/practice/configure" element={<PracticeConfigurationPage
                scope={{ levelIds: [...levelIds.keys()], lessonIds: [...lessonIds.keys()], itemIds: [...itemIds.keys()] }}
                labels={{ levels: [...levelIds.values()], lessons: [...lessonIds.values()], items: [...itemIds.values()] }} />} />
              <Route path="/practice/:attemptId" element={<PracticePlaceholder />} />
              <Route path="/levels/:levelId/lessons" element={
                <LessonsPage
                  selectedIds={lessonIds}
                  setSelected={(id, checked, label) => setLessonIds(current => updateSelection(current, [[id, label]], checked))}
                />
              } />
              <Route path="/lessons/:lessonId" element={
                <VocabularyPage
                  selectedIds={itemIds}
                  setSelected={(items, checked) => setItemIds(current => updateSelection(current, items, checked))}
                  clearSelection={() => setItemIds(new Map())}
                />
              } />
              <Route path="*" element={
                <Result status="404" title="Không tìm thấy trang" extra={<Link to="/">Về trang chủ</Link>} />
              } />
            </Routes>
          </main>
        </BrowserRouter>
      </QueryClientProvider>
    </ConfigProvider>
  )
}
