import { Button, Checkbox, Flex, Input, Radio, Select, Typography } from 'antd'
import { StrokeCanvas } from './StrokeCanvas'
import { draftAnswer } from './practiceApi'
import type { PracticeQuestion } from './practiceApi'

type QuestionProps = {
  content: PracticeQuestion['content']
  value: string
  disabled: boolean
  onChange: (value: string) => void
  onComposition: (active: boolean, value?: string) => void
}

export function SingleChoiceQuestion({ content, value, disabled, onChange }: QuestionProps) {
  return (
    <Radio.Group aria-label="Chọn một đáp án" value={value} disabled={disabled}
      onChange={event => onChange(event.target.value)}>
      <Flex vertical gap={12}>
        {content.options.map(option => <Radio key={option.id} value={option.id}>{option.text}</Radio>)}
      </Flex>
    </Radio.Group>
  )
}

export function HanziInputQuestion({ value, disabled, onChange, onComposition }: QuestionProps) {
  return <Input size="large" className="practice-hanzi" lang="zh-Hans" aria-label="Nhập chữ Hán"
    value={value} disabled={disabled} autoComplete="off" onChange={event => onChange(event.target.value)}
    onCompositionStart={() => onComposition(true)}
    onCompositionEnd={event => onComposition(false, event.currentTarget.value)} />
}

export function PinyinInputQuestion({ value, disabled, onChange, onComposition }: QuestionProps) {
  return <Input size="large" aria-label="Nhập Pinyin" placeholder="Nhập Pinyin có dấu hoặc dạng số"
    value={value} disabled={disabled} autoComplete="off" autoCapitalize="none" spellCheck={false}
    onChange={event => onChange(event.target.value)} onCompositionStart={() => onComposition(true)}
    onCompositionEnd={event => onComposition(false, event.currentTarget.value)} />
}

function AdvancedQuestion({ content, value, disabled, onChange, onComposition }: QuestionProps) {
  const answer = draftAnswer(content.type, value)
  const update = (next: typeof answer) => onChange(JSON.stringify(next))
  if ('optionIds' in answer) return <Checkbox.Group disabled={disabled} value={answer.optionIds}
    options={content.options.map(option => ({ value: option.id, label: option.text }))}
    onChange={optionIds => update({ optionIds })} />
  if ('boolean' in answer) return <Radio.Group disabled={disabled} value={answer.boolean} aria-label="Đúng hay sai"
    onChange={event => update({ boolean: event.target.value })}>
    <Radio value={true}>Đúng</Radio><Radio value={false}>Sai</Radio>
  </Radio.Group>
  if ('map' in answer) {
    const values = answer.map
    const fields = content.type === 'MATCHING' ? content.left : content.blanks
    return <Flex vertical gap={8}>
      {fields?.map(field => <label key={field.id}>
        {field.text}{' '}
        {content.type === 'MATCHING' ? <Select aria-label={field.text} disabled={disabled} allowClear
          value={values[field.id] || undefined} style={{ minWidth: 150 }}
          options={content.right?.map(option => ({ value: option.id, label: option.text }))}
          onChange={next => {
            const map = { ...values }
            if (next === undefined) delete map[field.id]
            else map[field.id] = next
            update({ map })
          }} /> : <Input aria-label={field.text} disabled={disabled} value={values[field.id] ?? ''}
          onChange={event => update({ map: { ...values, [field.id]: event.target.value } })}
          onCompositionStart={() => onComposition(true)}
          onCompositionEnd={event => onComposition(false, JSON.stringify({ map: { ...values, [field.id]: event.currentTarget.value } }))} />}
      </label>)}
    </Flex>
  }
  if ('tokenIds' in answer) {
    const tokens = content.tokens ?? []
    return <Flex vertical gap={8}>
      <Flex wrap gap={8} role="group" aria-label="Thứ tự đã chọn">
        {answer.tokenIds.map(id => <Button key={id} disabled={disabled} autoInsertSpace={false}
          onClick={() => update({ tokenIds: answer.tokenIds.filter(selected => selected !== id) })}>
          {tokens.find(token => token.id === id)?.text}
        </Button>)}
      </Flex>
      <Flex wrap gap={8} role="group" aria-label="Từ chưa chọn">
        {tokens.filter(token => !answer.tokenIds.includes(token.id)).map(token =>
          <Button key={token.id} disabled={disabled} autoInsertSpace={false} onClick={() => update({ tokenIds: [...answer.tokenIds, token.id] })}>{token.text}</Button>)}
      </Flex>
    </Flex>
  }
  if ('strokes' in answer) return <Flex vertical gap={8}>
    <Typography.Text>Viết theo mẫu <strong lang="zh-Hans">{content.target}</strong></Typography.Text>
    <StrokeCanvas strokes={answer.strokes} disabled={disabled} onChange={strokes => update({ strokes })} />
  </Flex>
  return <Input aria-label="Nhập bản dịch" value={value} disabled={disabled}
    onChange={event => onChange(event.target.value)} onCompositionStart={() => onComposition(true)}
    onCompositionEnd={event => onComposition(false, event.currentTarget.value)} />
}

const renderers: Partial<Record<PracticeQuestion['content']['type'], typeof AdvancedQuestion>> = {
  SINGLE_CHOICE: SingleChoiceQuestion,
  HANZI_INPUT: HanziInputQuestion,
  PINYIN_INPUT: PinyinInputQuestion,
}

export function QuestionRenderer(props: QuestionProps) {
  const Renderer = renderers[props.content.type] ?? AdvancedQuestion
  return (
    <Flex vertical gap={16}>
      <Typography.Title level={2} className="practice-prompt">{props.content.text}</Typography.Title>
      <Renderer {...props} />
    </Flex>
  )
}

