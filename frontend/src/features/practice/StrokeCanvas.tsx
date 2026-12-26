import { useEffect, useRef, useState, type PointerEvent } from 'react'
import { Button, Flex } from 'antd'
import type { Point, Strokes } from './practiceApi'

export function StrokeCanvas({ strokes, disabled = false, onChange }: {
  strokes: Strokes; disabled?: boolean; onChange?: (strokes: Strokes) => void
}) {
  const canvas = useRef<HTMLCanvasElement>(null)
  const pointer = useRef<number | null>(null)
  const [drawing, setDrawing] = useState<Point[]>([])
  const current = useRef<Point[]>([])

  useEffect(() => {
    const context = canvas.current?.getContext('2d')
    if (!context) return
    const size = 288
    context.clearRect(0, 0, size, size)
    context.strokeStyle = '#d0a49a'
    context.setLineDash([4, 4])
    context.beginPath()
    context.moveTo(size / 2, 0)
    context.lineTo(size / 2, size)
    context.moveTo(0, size / 2)
    context.lineTo(size, size / 2)
    context.stroke()
    context.setLineDash([])
    context.strokeStyle = '#361c17'
    context.fillStyle = '#361c17'
    context.lineWidth = 4
    context.lineCap = 'round'
    for (const stroke of [...strokes, drawing]) {
      const start = stroke[0]
      if (!start) continue
      context.beginPath()
      if (stroke.length === 1) {
        context.arc(start[0] * size, start[1] * size, 2, 0, Math.PI * 2)
        context.fill()
      } else {
        context.moveTo(start[0] * size, start[1] * size)
        for (const [x, y] of stroke.slice(1)) context.lineTo(x * size, y * size)
        context.stroke()
      }
    }
  }, [drawing, strokes])

  function point(event: PointerEvent<HTMLCanvasElement>): Point {
    const rect = event.currentTarget.getBoundingClientRect()
    const clamp = (value: number) => Math.round(Math.min(1, Math.max(0, value)) * 1000) / 1000
    return [clamp((event.clientX - rect.left) / rect.width), clamp((event.clientY - rect.top) / rect.height)]
  }

  function append(event: PointerEvent<HTMLCanvasElement>) {
    if (current.current.length >= 256) current.current = current.current.filter((_, index) => index % 2 === 0)
    current.current = [...current.current, point(event)]
    setDrawing(current.current)
  }

  function finish(event: PointerEvent<HTMLCanvasElement>, cancelled: boolean) {
    if (event.pointerId !== pointer.current) return
    if (!cancelled && !disabled) {
      append(event)
      onChange?.([...strokes, current.current])
    }
    pointer.current = null
    current.current = []
    setDrawing([])
  }

  return <Flex vertical gap={8} align="start">
    <canvas ref={canvas} width={288} height={288} aria-label="Ô viết nét chữ Hán"
      style={{ maxWidth: '100%', touchAction: 'none', border: '1px solid #b78e82', borderRadius: 6 }}
      onPointerDown={event => {
        if (disabled || pointer.current !== null || event.button !== 0 || strokes.length >= 32) return
        pointer.current = event.pointerId
        event.currentTarget.setPointerCapture(event.pointerId)
        append(event)
      }}
      onPointerMove={event => { if (!disabled && event.pointerId === pointer.current) append(event) }}
      onPointerUp={event => finish(event, false)}
      onPointerCancel={event => finish(event, true)}
      onLostPointerCapture={event => finish(event, true)} />
    {!disabled && <Flex gap={8}>
      <Button onClick={() => onChange?.(strokes.slice(0, -1))} disabled={!strokes.length}>Hoàn tác nét</Button>
      <Button onClick={() => onChange?.([])} disabled={!strokes.length}>Xóa nét</Button>
    </Flex>}
  </Flex>
}
