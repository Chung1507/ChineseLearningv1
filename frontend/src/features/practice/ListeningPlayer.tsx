import { useEffect, useRef, useState } from 'react'
import { Alert, Button, Flex, Typography } from 'antd'
import { ApiError } from '../../lib/api'
import { fetchAudio } from './practiceApi'

import { mandarinVoice } from './listeningVoice'

export function ListeningPlayer({ attemptId, stimulusId }: { attemptId: string; stimulusId: string }) {
  const pending = useRef<AbortController | null>(null)
  const output = useRef<AudioContext | null>(null)
  const source = useRef<AudioBufferSourceNode | null>(null)
  const utterance = useRef<SpeechSynthesisUtterance | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [remaining, setRemaining] = useState<number>()

  useEffect(() => () => {
    pending.current?.abort()
    if (source.current) source.current.stop()
    if (output.current) void output.current.close()
    if (utterance.current) window.speechSynthesis.cancel()
  }, [])

  async function play() {
    if (pending.current || remaining === 0) return
    const controller = new AbortController()
    pending.current = controller
    setBusy(true)
    setError('')
    try {
      const context = output.current ?? new AudioContext()
      output.current = context
      await context.resume()
      const response = await fetchAudio(attemptId, stimulusId, controller.signal)
      const quota = response.headers.get('X-Audio-Plays-Remaining')
      if (quota !== null) setRemaining(Number(quota))
      if (response.headers.get('Content-Type')?.startsWith('audio/')) {
        const buffer = await context.decodeAudioData(await response.arrayBuffer())
        if (controller.signal.aborted) return
        const node = context.createBufferSource()
        source.current = node
        node.buffer = buffer
        node.connect(context.destination)
        await new Promise<void>((resolve, reject) => {
          const timer = window.setTimeout(() => {
            node.onended = null
            source.current = null
            node.stop()
            reject(new Error('Quá thời gian phát audio.'))
          }, buffer.duration * 1000 + 3000)
          node.onended = () => {
            window.clearTimeout(timer)
            source.current = null
            resolve()
          }
          node.start()
        })
      } else {
        const voice = mandarinVoice()
        if (!voice) throw new Error('Trình duyệt không có giọng Mandarin cục bộ.')
        const body: { browserText: string } = await response.json()
        if (controller.signal.aborted) return
        const speech = new SpeechSynthesisUtterance(body.browserText)
        utterance.current = speech
        speech.lang = voice.lang
        speech.voice = voice
        await new Promise<void>((resolve, reject) => {
          speech.onend = () => resolve()
          speech.onerror = () => reject(new Error('Không thể phát giọng Mandarin trên trình duyệt.'))
          window.speechSynthesis.speak(speech)
        })
        utterance.current = null
      }
    } catch (failure) {
      if (controller.signal.aborted) return
      if (failure instanceof ApiError && failure.problem.code === 'AUDIO_LIMIT') setRemaining(0)
      setError(failure instanceof Error ? failure.message : 'Không thể phát audio.')
    } finally {
      pending.current = null
      if (!controller.signal.aborted) setBusy(false)
    }
  }

  return <Flex vertical gap={8} align="start">
    <Button onClick={() => void play()} loading={busy} disabled={busy || remaining === 0}>Phát audio</Button>
    {remaining !== undefined && <Typography.Text role="status">Còn {remaining} lượt nghe</Typography.Text>}
    {error && <Alert type="warning" title={error} />}
  </Flex>
}
