import { lazy, Suspense, useEffect, useState } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { ConfigProvider, Result } from 'antd'
import { BrowserRouter, Link, NavLink, Route, Routes, useLocation, useMatch } from 'react-router'
import { LessonsPage, LevelsPage, KnowledgeItemsPage } from '../features/knowledge/KnowledgePages'
import { PracticeConfigurationPage } from '../features/practice/PracticePages'
import { PracticePage, ResumePracticeLink } from '../features/practice/PracticePage'
import { ResultPage } from '../features/result/ResultPage'
import { AccountNav, AccountHome, HistoryPage } from '../features/account/AccountPages'
import { skills, skillLabels } from '../lib/skills'
const AdminContentPage = lazy(() => import('../features/admin/AdminContentPage').then(module => ({ default: module.AdminContentPage })))

const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false, staleTime: 30_000 } } })

const practicePath = '/practice/configure'
const fontFamily = 'Inter, "Segoe UI", system-ui, sans-serif'
const skillDetails = {
  VOCABULARY: ['词', 'Mở rộng vốn từ'],
  LISTENING: ['听', 'Làm quen âm điệu'],
  WRITING: ['写', 'Luyện viết chữ Hán'],
  GRAMMAR: ['句', 'Nắm mẫu câu'],
  READING: ['读', 'Rèn khả năng đọc hiểu'],
}

function Brand() {
  return <><span className="brand-mark" aria-hidden="true" lang="zh-Hans">学</span><span>Chinese<span className="brand-accent">Learning</span></span></>
}

function SiteHeader() {
  const practice = useMatch('/practice/:attemptId')
  const configuration = useMatch(practicePath)
  const practicing = Boolean(practice && !configuration)
  return (
    <header className="site-header">
      <div className="page-width header-content">
        {practicing ? <span className="brand"><Brand /></span> : <Link className="brand" to="/"><Brand /></Link>}
        {practicing ? <span className="session-label">Bài đang làm</span> : <>
          <nav className="main-nav" aria-label="Điều hướng chính">
            <NavLink end to="/">Học theo HSK</NavLink>
            <NavLink to={practicePath}>Luyện tập</NavLink>
          </nav>
          <div className="account-nav"><AccountNav /></div>
        </>}
      </div>
    </header>
  )
}

function SelectionBar({ levels, lessons, items }: { levels: number; lessons: number; items: number }) {
  const { pathname } = useLocation()
  const inLibrary = pathname === '/' || pathname.startsWith('/levels/') || pathname.startsWith('/lessons/')
  if (!inLibrary || levels + lessons + items === 0) return null
  const summary = [levels && `${levels} cấp độ`, lessons && `${lessons} bài`, items && `${items} mục`].filter(Boolean).join(' · ')
  return <div className="selection-bar">
    <div aria-live="polite"><strong>Đã chọn</strong><span>{summary}</span></div>
    <Link className="action-link action-primary" to={practicePath}>Luyện phần đã chọn <span aria-hidden="true">→</span></Link>
  </div>
}

function RoutePosition() {
  const { pathname, hash } = useLocation()
  useEffect(() => {
    if (hash === '#hsk') document.getElementById('hsk')?.scrollIntoView()
    else window.scrollTo(0, 0)
  }, [pathname, hash])
  return null
}

function HomePage(props: Parameters<typeof LevelsPage>[0]) {
  return <div className="home-page">
    <section className="home-hero" aria-labelledby="hero-heading">
      <div className="hero-copy">
        <h1 id="hero-heading">Tiếng Trung,<br /><em>mỗi ngày một chút.</em></h1>
        <p>Học theo cấp độ HSK, khám phá từ mới và luyện từng kỹ năng theo nhịp của bạn.</p>
        <div className="hero-actions">
          <Link className="action-link hero-primary" to="/#hsk">Khám phá bài học <span aria-hidden="true">↓</span></Link>
          <Link className="action-link hero-secondary" to={practicePath + '?mode=PRACTICE'}>Luyện tập ngay <span aria-hidden="true">→</span></Link>
        </div>
      </div>
      <div className="hero-art" aria-hidden="true">
        <div className="hero-orbit" />
        <div className="flashcard-back" />
        <div className="flashcard-front"><span lang="zh-Hans">你好</span><small>nǐ hǎo · xin chào</small></div>
        <span className="hero-spark">✦</span>
      </div>
    </section>
    <AccountHome />
    <ResumePracticeLink />
    <div className="learning-board">
      <section className="learning-panel" id="hsk" aria-labelledby="hsk-heading">
        <LevelsPage {...props} />
      </section>
      <section className="learning-panel skill-panel" aria-labelledby="skills-heading">
        <div className="section-heading">
          <h2 id="skills-heading">Luyện theo kỹ năng</h2>
          <Link to={practicePath + '?mode=TEST'}>Tạo bài kiểm tra <span aria-hidden="true">→</span></Link>
        </div>
        <div className="skill-grid">
          {skills.map(skill => <Link className="skill-card" key={skill} to={`${practicePath}?skill=${skill}`}>
            <span className="skill-mark" lang="zh-Hans" aria-hidden="true">{skillDetails[skill][0]}</span>
            <strong>{skillLabels[skill]}</strong>
            <span>{skillDetails[skill][1]}</span>
            <span className="skill-arrow" aria-hidden="true">↗</span>
          </Link>)}
        </div>
      </section>
    </div>
  </div>
}

function updateSelection(current: ReadonlyMap<string, string>, entries: [string, string][], checked: boolean) {
  const next = new Map(current)
  for (const [id, label] of entries) {
    if (checked) next.set(id, label)
    else next.delete(id)
  }
  return next
}

function ConfigurationRoute(props: Parameters<typeof PracticeConfigurationPage>[0]) {
  const location = useLocation()
  return <PracticeConfigurationPage key={location.search} {...props} />
}

export default function App() {
  const [levelIds, setLevelIds] = useState<ReadonlyMap<string, string>>(new Map())
  const [lessonIds, setLessonIds] = useState<ReadonlyMap<string, string>>(new Map())
  const [itemIds, setItemIds] = useState<ReadonlyMap<string, string>>(new Map())

  return (
    <ConfigProvider theme={{ token: {
      colorPrimary: '#a5412c', colorText: '#252839', colorTextSecondary: '#5e6071',
      colorBorder: '#ded8cf', colorBgLayout: '#f8f5ef', borderRadius: 12, fontFamily, controlHeight: 42,
    } }}>
      <QueryClientProvider client={queryClient}>
        <BrowserRouter>
          <RoutePosition />
          <a className="skip-link" href="#main-content">Đến nội dung chính</a>
          <SiteHeader />
          <main id="main-content" tabIndex={-1} className="page-width page-content">
            <Routes>
              <Route path="/" element={<HomePage selectedIds={levelIds}
                setSelected={(id, checked, label) => setLevelIds(current => updateSelection(current, [[id, label]], checked))} />} />
              <Route path="/practice/configure" element={<ConfigurationRoute
                scope={{ levelIds: [...levelIds.keys()], lessonIds: [...lessonIds.keys()], itemIds: [...itemIds.keys()] }}
                labels={{ levels: [...levelIds.values()], lessons: [...lessonIds.values()], items: [...itemIds.values()] }} />} />
              <Route path="/history" element={<HistoryPage />} />
              <Route path="/admin/content" element={<Suspense fallback={<span role="status">Đang tải quản trị nội dung…</span>}><AdminContentPage /></Suspense>} />
              <Route path="/practice/:attemptId" element={<PracticePage />} />
              <Route path="/practice/:attemptId/result" element={<ResultPage />} />
              <Route path="/levels/:levelId/lessons" element={
                <LessonsPage
                  selectedIds={lessonIds}
                  setSelected={(id, checked, label) => setLessonIds(current => updateSelection(current, [[id, label]], checked))}
                />
              } />
              <Route path="/lessons/:lessonId" element={
                <KnowledgeItemsPage
                  selectedIds={itemIds}
                  setSelected={(items, checked) => setItemIds(current => updateSelection(current, items, checked))}
                  clearSelection={() => setItemIds(new Map())}
                />
              } />
              <Route path="*" element={
                <Result status="404" title="Không tìm thấy trang" extra={<Link to="/">Về trang chủ</Link>} />
              } />
            </Routes>
            <SelectionBar levels={levelIds.size} lessons={lessonIds.size} items={itemIds.size} />
          </main>
        </BrowserRouter>
      </QueryClientProvider>
    </ConfigProvider>
  )
}
