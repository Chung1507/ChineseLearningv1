import { lazy, Suspense, useEffect, useState, type ReactNode } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { Alert, Button, ConfigProvider, Result, Spin } from 'antd'
import { BrowserRouter, Link, Navigate, NavLink, Route, Routes, useLocation, useMatch, useNavigate, useSearchParams } from 'react-router'
import { LessonsPage, LevelsPage, KnowledgeItemsPage } from '../features/knowledge/KnowledgePages'
import { HskSkillsPage } from '../features/knowledge/HskSkillsPage'
import { PracticeConfigurationPage } from '../features/practice/PracticePages'
import { PracticePage, ResumePracticeLink } from '../features/practice/PracticePage'
import { ResultPage } from '../features/result/ResultPage'
import { AccountNav, AccountHome, HistoryPage } from '../features/account/AccountPages'
import { useAccount } from '../features/account/useAccount'
import { skills, skillLabels } from '../lib/skills'
const AdminSystemPage = lazy(() => import('../features/admin/AdminSystemPage'))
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

function HomeBanner() {
  const [index, setIndex] = useState(0)
  const [hovered, setHovered] = useState(false)
  const [focused, setFocused] = useState(false)

  useEffect(() => {
    if (hovered || focused) return
    const timer = window.setInterval(() => setIndex(current => (current + 1) % 2), 2000)
    return () => window.clearInterval(timer)
  }, [hovered, focused])

  return <section className="home-hero" aria-label="Giới thiệu học tiếng Trung"
    onPointerEnter={event => { if (event.pointerType !== 'touch') setHovered(true) }}
    onPointerLeave={() => setHovered(false)}>
    <div className="hero-slides" aria-live="off"
      onFocusCapture={event => setFocused(event.target.matches(':focus-visible'))}
      onBlurCapture={event => { if (!event.currentTarget.contains(event.relatedTarget)) setFocused(false) }}>
      <div className="hero-slide" data-active={index === 0} inert={index !== 0} role="group" aria-label="1 trên 2">
        <div className="hero-copy">
          <h1>Tiếng Trung,<br /><em>mỗi ngày một chút.</em></h1>
          <p>Học theo cấp độ HSK, khám phá từ mới và luyện từng kỹ năng theo nhịp của bạn.</p>
          <div className="hero-actions">
            <Link className="action-link hero-primary" to="/#hsk">Khám phá bài học <span aria-hidden="true">↓</span></Link>
            <Link className="action-link hero-secondary" to={practicePath + '?mode=PRACTICE'}>Luyện tập ngay <span aria-hidden="true">→</span></Link>
          </div>
        </div>
        <BannerArt hanzi="你好" pinyin="nǐ hǎo" meaning="xin chào" />
      </div>
      <div className="hero-slide hero-slide-practice" data-active={index === 1} inert={index !== 1} role="group" aria-label="2 trên 2">
        <div className="hero-copy">
          <h1>Học từ mới,<br /><em>nhớ qua luyện tập.</em></h1>
          <p>Ôn từ vựng bằng câu hỏi ngắn hoặc thử sức với một bài kiểm tra HSK.</p>
          <div className="hero-actions">
            <Link className="action-link hero-primary" to={practicePath + '?skill=VOCABULARY'}>Luyện từ vựng <span aria-hidden="true">→</span></Link>
            <Link className="action-link hero-secondary" to={practicePath + '?mode=TEST'}>Tạo bài kiểm tra <span aria-hidden="true">→</span></Link>
          </div>
        </div>
        <BannerArt hanzi="加油" pinyin="jiāyóu" meaning="cố lên" />
      </div>
    </div>
  </section>
}

function BannerArt({ hanzi, pinyin, meaning }: { hanzi: string; pinyin: string; meaning: string }) {
  return <div className="hero-art">
    <div className="hero-orbit" aria-hidden="true" />
    <div className="flashcard-back" aria-hidden="true" />
    <div className="flashcard-front">
      <div className="flashcard-word">
        <span lang="zh-Hans">{hanzi}</span>
        <small><span lang="zh-Latn-pinyin">{pinyin}</span> · {meaning}</small>
      </div>
    </div>
    <span className="hero-bow" aria-hidden="true"><span /></span>
    <span className="hero-spark" aria-hidden="true">✦</span>
  </div>
}

function Brand() {
  return <><span className="brand-mark" aria-hidden="true" lang="zh-Hans">学</span><span>Chinese<span className="brand-accent">Learning</span></span></>
}

const loginReturnKey = 'chineselearning.login-return'

function localReturnPath(value: unknown) {
  if (typeof value !== 'string' || !value.startsWith('/') || value.startsWith('//') || value.includes('\\')) return '/'
  const target = new URL(value, window.location.origin)
  return target.origin === window.location.origin && target.pathname !== '/login'
    ? target.pathname + target.search + target.hash : '/'
}

function AuthenticationGate({ children }: { children: ReactNode }) {
  const account = useAccount()
  const location = useLocation()
  const navigate = useNavigate()
  const [search] = useSearchParams()
  const onLogin = location.pathname === '/login'
  const loginError = search.get('login')
  const loggedIn = !!account.data?.user

  useEffect(() => {
    if (!loggedIn) return
    let target = '/'
    try {
      target = localReturnPath(sessionStorage.getItem(loginReturnKey))
      sessionStorage.removeItem(loginReturnKey)
    } catch {
      // Sign-in can still continue when browser storage is unavailable.
    }
    if (onLogin || (location.pathname === '/' && target !== '/')) {
      void navigate(target, { replace: true })
    }
  }, [loggedIn, onLogin, location.pathname, navigate])

  if (loggedIn) return onLogin ? <div className="login-loading"><Spin aria-label="Đang mở trang học" /></div> : children
  if (account.isSuccess && !onLogin) {
    const error = loginError === 'failed' || loginError === 'account_locked' ? '?login=' + loginError : ''
    return <Navigate to={'/login' + error} replace
      state={error ? undefined : { from: location.pathname + location.search + location.hash }} />
  }

  function saveDestination() {
    try {
      const from = location.state?.from
      if (typeof from === 'string') sessionStorage.setItem(loginReturnKey, localReturnPath(from))
    } catch {
      // The existing OAuth callback returns to the home page by default.
    }
  }

  return <main className="login-shell">
    <div className="login-panel">
      <section className="login-learning" aria-labelledby="login-learning-heading">
        <h2 id="login-learning-heading">Tiếng Trung từ <em>lời chào đầu tiên.</em></h2>
      </section>
      <section className="login-content" aria-labelledby="login-heading">
        <div className="brand login-brand"><Brand /></div>
        <div className="login-form">
          <h1 id="login-heading">Đăng nhập</h1>
          <p>Tiếp tục học và lưu tiến độ HSK.</p>
          <div className="login-actions">
            {loginError === 'account_locked' && <Alert type="warning" showIcon title="Tài khoản đã bị khóa"
              description="Vui lòng liên hệ quản trị viên để được hỗ trợ." />}
            {loginError === 'failed' && <Alert type="error" showIcon title="Không thể đăng nhập với Google."
              description="Bạn có thể thử lại bên dưới." />}
            {account.isPending && <div className="login-loading" role="status"><Spin /> Đang kiểm tra phiên đăng nhập…</div>}
            {account.isError && <Alert type="error" showIcon title="Không thể kết nối để đăng nhập."
              action={<Button onClick={() => void account.refetch()}>Thử lại</Button>} />}
            {account.isSuccess && (account.data.googleEnabled
              ? <a className="login-google" href="/oauth2/authorization/google" onClick={saveDestination}>
                <span className="login-google-icon" aria-hidden="true">
                  <svg viewBox="0 0 48 48" width="18" height="18" focusable="false">
                    <path fill="#EA4335" d="M24 9.5c3.54 0 6.71 1.22 9.2 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5Z" />
                    <path fill="#4285F4" d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.25 5.48-4.78 7.18l7.82 6.07c4.55-4.2 7-10.38 7-17.72Z" />
                    <path fill="#FBBC05" d="M10.53 28.59a14.48 14.48 0 0 1 0-9.18l-7.98-6.19a24.02 24.02 0 0 0 0 21.56l7.98-6.19Z" />
                    <path fill="#34A853" d="M24 48c6.48 0 11.93-2.13 15.9-5.73l-7.82-6.07a14.49 14.49 0 0 1-21.55-7.61l-7.98 6.19C6.5 42.62 14.61 48 24 48Z" />
                  </svg>
                </span>
                Đăng nhập với Google
              </a>
              : <Alert type="info" showIcon title="Đăng nhập Google chưa được bật trên máy chủ." />)}
            <details className="login-help">
              <summary>Gặp vấn đề khi đăng nhập?</summary>
              <p>Chọn tài khoản Google bạn đã dùng trước đây để mở lại lịch sử học. Nếu tài khoản bị khóa, hãy liên hệ quản trị viên.</p>
            </details>
          </div>
        </div>
      </section>
    </div>
  </main>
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
    <HomeBanner />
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
      colorPrimary: '#ac315f', colorLink: '#ac315f', colorText: '#38232f', colorTextSecondary: '#69515e',
      colorBorder: '#edcbd9', colorBgLayout: '#fff2f6', colorBgContainer: '#fffdfc',
      borderRadius: 12, fontFamily, controlHeight: 42,
    } }}>
      <QueryClientProvider client={queryClient}>
        <BrowserRouter>
          <AuthenticationGate>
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
                <Route path="/admin/system" element={<Suspense fallback={<span role="status">Đang tải quản trị hệ thống…</span>}><AdminSystemPage /></Suspense>} />
                <Route path="/admin/content" element={<Suspense fallback={<span role="status">Đang tải quản trị nội dung…</span>}><AdminContentPage /></Suspense>} />
                <Route path="/practice/:attemptId" element={<PracticePage />} />
                <Route path="/practice/:attemptId/result" element={<ResultPage />} />
                <Route path="/levels/:levelId/lessons" element={
                  <LessonsPage
                    selectedIds={lessonIds}
                    setSelected={(id, checked, label) => setLessonIds(current => updateSelection(current, [[id, label]], checked))}
                  />
                } />
                <Route path="/hsk/:level/skills" element={<HskSkillsPage />} />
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
          </AuthenticationGate>
        </BrowserRouter>
      </QueryClientProvider>
    </ConfigProvider>
  )
}
