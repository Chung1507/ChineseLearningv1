import { useState } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { ConfigProvider, Flex, Result, Tag } from 'antd'
import { BrowserRouter, Link, Route, Routes } from 'react-router'
import { LessonsPage, LevelsPage, VocabularyPage } from '../features/knowledge/KnowledgePages'

const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false, staleTime: 30_000 } } })

function updateSelection(current: ReadonlySet<string>, ids: string[], checked: boolean) {
  const next = new Set(current)
  for (const id of ids) {
    if (checked) next.add(id)
    else next.delete(id)
  }
  return next
}

export default function App() {
  const [lessonIds, setLessonIds] = useState<ReadonlySet<string>>(new Set())
  const [itemIds, setItemIds] = useState<ReadonlySet<string>>(new Set())

  return (
    <ConfigProvider theme={{ token: { colorPrimary: '#a53b27', borderRadius: 10 } }}>
      <QueryClientProvider client={queryClient}>
        <BrowserRouter>
          <header className="site-header">
            <Flex className="page-width header-content" wrap gap={12} align="center" justify="space-between">
              <Link className="brand" to="/">ChineseLearning</Link>
              <Flex wrap gap={8} aria-live="polite">
                <Tag>{lessonIds.size} bài đã chọn</Tag>
                <Tag>{itemIds.size} từ đã chọn</Tag>
              </Flex>
            </Flex>
          </header>
          <main className="page-width page-content">
            <Routes>
              <Route path="/" element={<LevelsPage />} />
              <Route path="/levels/:levelId/lessons" element={
                <LessonsPage
                  selectedIds={lessonIds}
                  setSelected={(id, checked) => setLessonIds(current => updateSelection(current, [id], checked))}
                />
              } />
              <Route path="/lessons/:lessonId" element={
                <VocabularyPage
                  selectedIds={itemIds}
                  setSelected={(ids, checked) => setItemIds(current => updateSelection(current, ids, checked))}
                  clearSelection={() => setItemIds(new Set())}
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
