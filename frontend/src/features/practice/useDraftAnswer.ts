import { useEffect, useRef, useState } from 'react'
import { ApiError } from '../../lib/api'
import { answerValue, draftAnswer, saveAnswer, type PracticeQuestion } from './practiceApi'

type SaveState = 'idle' | 'pending' | 'saving' | 'saved' | 'error'

export function useDraftAnswer(id: string, question: PracticeQuestion, onSaved: (question: PracticeQuestion) => void) {
  const initial = answerValue(question.answer)
  const [value, setValue] = useState(initial)
  const [status, setStatus] = useState<SaveState>(question.answer ? 'saved' : 'idle')
  const [error, setError] = useState('')
  const [stale, setStale] = useState(false)
  const [composing, setComposing] = useState(false)
  const latest = useRef(initial)
  const saved = useRef(initial)
  const revision = useRef(question.revision)
  const composition = useRef(false)
  const locked = useRef(question.status === 'CONFIRMED')
  const active = useRef(true)
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)
  const inFlight = useRef<Promise<void> | undefined>(undefined)

  useEffect(() => {
    active.current = true
    const warnIfUnsaved = (event: BeforeUnloadEvent) => {
      if (latest.current !== saved.current || inFlight.current) event.preventDefault()
    }
    window.addEventListener('beforeunload', warnIfUnsaved)
    return () => {
      active.current = false
      clearTimeout(timer.current)
      window.removeEventListener('beforeunload', warnIfUnsaved)
    }
  }, [])

  function flush(): Promise<void> {
    clearTimeout(timer.current)
    if (inFlight.current) return inFlight.current
    if (!active.current || locked.current || composition.current || latest.current === saved.current) {
      return Promise.resolve()
    }
    const drain = async () => {
      try {
        while (active.current && !locked.current && !composition.current && latest.current !== saved.current) {
          const sending = latest.current
          setStatus('saving')
          const payload = draftAnswer(question.content.type, sending)
          const response = await saveAnswer(id, question.questionId, payload, revision.current)
          revision.current = response.revision
          saved.current = sending
          onSaved(response)
        }
        if (active.current) setStatus(latest.current === saved.current ? 'saved' : 'pending')
      } catch (failure) {
        if (active.current) {
          setStale(failure instanceof ApiError && ['STALE_ANSWER', 'ANSWER_CONFIRMED'].includes(failure.problem.code ?? ''))
          setError(failure instanceof Error ? failure.message : 'Không thể lưu đáp án.')
          setStatus('error')
        }
        throw failure
      }
    }
    inFlight.current = drain().finally(() => { inFlight.current = undefined })
    return inFlight.current
  }

  function schedule() {
    clearTimeout(timer.current)
    if (composition.current || locked.current) return
    if (latest.current === saved.current && !inFlight.current) {
      setStatus(revision.current ? 'saved' : 'idle')
      return
    }
    setStatus('pending')
    timer.current = setTimeout(() => void flush().catch(() => undefined), 500)
  }

  function change(next: string) {
    latest.current = next
    setValue(next)
    schedule()
  }

  function compose(isComposing: boolean, next?: string) {
    composition.current = isComposing
    setComposing(isComposing)
    clearTimeout(timer.current)
    if (!isComposing && next !== undefined) change(next)
  }

  function lock() {
    locked.current = true
    clearTimeout(timer.current)
  }

  function reset(updated: PracticeQuestion) {
    const next = answerValue(updated.answer)
    latest.current = next
    saved.current = next
    revision.current = updated.revision
    locked.current = updated.status === 'CONFIRMED'
    setValue(next)
    setError('')
    setStale(false)
    setStatus(updated.answer ? 'saved' : 'idle')
  }

  return { value, status, error, stale, composing, change, compose, flush, lock, reset }
}

