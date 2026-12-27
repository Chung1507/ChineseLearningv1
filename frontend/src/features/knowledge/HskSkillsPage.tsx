import { useRef, useState, type PointerEvent } from 'react'
import { Alert, Button, Card, Flex, Radio, Typography } from 'antd'
import { Link, useParams } from 'react-router'
import { mandarinVoice } from '../practice/listeningVoice'
import { hskCharacters } from './hskCharacters'

function playMandarin(text: string) {
  const voice = mandarinVoice()
  if (!voice) return false
  const sample = new SpeechSynthesisUtterance(text)
  sample.voice = voice
  sample.lang = voice.lang
  sample.rate = 0.85
  window.speechSynthesis.cancel()
  window.speechSynthesis.speak(sample)
  return true
}

function CharacterWritingPad({ character }: { character: string }) {
  const canvas = useRef<HTMLCanvasElement | null>(null)
  const pointer = useRef<number | null>(null)
  const [showModel, setShowModel] = useState(false)
  const size = 240

  function point(event: PointerEvent<HTMLCanvasElement>) {
    const rect = event.currentTarget.getBoundingClientRect()
    return [(event.clientX - rect.left) * size / rect.width, (event.clientY - rect.top) * size / rect.height] as const
  }

  function start(event: PointerEvent<HTMLCanvasElement>) {
    if (pointer.current !== null || event.button !== 0) return
    const ctx = event.currentTarget.getContext('2d')
    if (!ctx) return
    pointer.current = event.pointerId
    event.currentTarget.setPointerCapture(event.pointerId)
    const [x, y] = point(event)
    ctx.strokeStyle = '#38232f'
    ctx.lineWidth = 5
    ctx.lineCap = 'round'
    ctx.lineJoin = 'round'
    ctx.beginPath()
    ctx.moveTo(x, y)
    ctx.lineTo(x + 0.1, y + 0.1)
    ctx.stroke()
  }

  function draw(event: PointerEvent<HTMLCanvasElement>) {
    if (pointer.current !== event.pointerId) return
    const ctx = event.currentTarget.getContext('2d')
    if (!ctx) return
    ctx.lineTo(...point(event))
    ctx.stroke()
  }

  function end(event: PointerEvent<HTMLCanvasElement>) {
    if (pointer.current === event.pointerId) pointer.current = null
  }

  return <Flex vertical align="start" gap={8}>
    <div className="hsk-writing-pad">
      {showModel && <span lang="zh-Hans" aria-hidden="true">{character}</span>}
      <canvas ref={canvas} width={size} height={size} aria-label={`Ô tập viết chữ ${character}`}
        onPointerDown={start} onPointerMove={draw} onPointerUp={end} onPointerCancel={end} onLostPointerCapture={end} />
    </div>
    <Flex gap={8} wrap>
      <Button onClick={() => canvas.current?.getContext('2d')?.clearRect(0, 0, size, size)}>Xóa nét</Button>
      <Button aria-pressed={showModel} onClick={() => setShowModel(!showModel)}>
        {showModel ? 'Ẩn mẫu' : 'Hiện mẫu'}
      </Button>
    </Flex>
  </Flex>
}

function CharacterPractice({ level }: { level: number }) {
  const [kind, setKind] = useState<'reading' | 'writing'>('reading')
  const [page, setPage] = useState(0)
  const [selected, setSelected] = useState('')
  const [voiceError, setVoiceError] = useState(false)
  const characters = Array.from(kind === 'reading'
    ? hskCharacters[level - 1].reading
    : (hskCharacters[Math.max(level - 1, 1)].writing ?? ''))
  const pageSize = 48
  const pageCount = Math.ceil(characters.length / pageSize)
  const visible = characters.slice(page * pageSize, (page + 1) * pageSize)

  return <Card>
    <Flex vertical gap={16}>
      <Radio.Group aria-label="Danh mục chữ Hán" buttonStyle="solid" value={kind}
        onChange={event => { setKind(event.target.value); setPage(0); setSelected(''); setVoiceError(false) }}>
        <Radio.Button value="reading">Chữ nhận đọc</Radio.Button>
        <Radio.Button value="writing">Chữ cần viết</Radio.Button>
      </Radio.Group>
      <Typography.Text type="secondary">
        {characters.length} chữ · {kind === 'writing' && level <= 2 ? 'Danh mục viết chung HSK 1–2' : `Danh mục bổ sung ở HSK ${level}`}
      </Typography.Text>
      <div className="hsk-character-grid" aria-label="Chọn chữ để xem">
        {visible.map(character => <Button key={character} lang="zh-Hans"
          type={selected === character ? 'primary' : 'default'} aria-pressed={selected === character}
          onClick={() => { setSelected(character); setVoiceError(false) }}>{character}</Button>)}
      </div>
      <Flex gap={8} wrap align="center">
        <Button disabled={page === 0} onClick={() => setPage(page - 1)}>Trang trước</Button>
        <Button disabled={page + 1 >= pageCount} onClick={() => setPage(page + 1)}>Trang sau</Button>
        <Typography.Text type="secondary" aria-live="polite">{page + 1}/{pageCount}</Typography.Text>
      </Flex>
      {selected && <Flex vertical gap={10}>
        <section className="hsk-character-preview" aria-label="Chữ đã chọn">
          <strong lang="zh-Hans">{selected}</strong>
          <Flex vertical gap={8} align="start">
            <Typography.Text>{kind === 'writing' ? 'Viết chữ trong ô rồi bật mẫu để tự đối chiếu.' : 'Thử đọc chữ, sau đó nghe để đối chiếu.'}</Typography.Text>
            <Button onClick={() => setVoiceError(!playMandarin(selected))}>Nghe cách đọc</Button>
            {voiceError && <Typography.Text role="status">Thiết bị chưa có giọng tiếng Quan thoại.</Typography.Text>}
          </Flex>
        </section>
        {kind === 'writing' && <CharacterWritingPad key={selected} character={selected} />}
      </Flex>}
    </Flex>
  </Card>
}

export function HskSkillsPage() {
  const { level = '' } = useParams()
  const levelNo = Number(level)
  if (![1, 2, 3].includes(levelNo)) return <Alert type="warning" title="Cấp độ HSK không hợp lệ." />

  return <section className="hsk-lessons hsk-study">
    <Link className="back-link" to="/#hsk">← Tất cả cấp độ</Link>
    <header className="hsk-lessons-header">
      <Typography.Title level={1}>Chữ Hán HSK {levelNo}</Typography.Title>
      <p><a href="https://www.chinesetest.cn/hsk?lang=cn" target="_blank" rel="noreferrer">Đề cương và đề mẫu chính thức ↗</a></p>
      <span aria-hidden="true" lang="zh-Hans">学</span>
    </header>
    <CharacterPractice level={levelNo} key={levelNo} />
  </section>
}
