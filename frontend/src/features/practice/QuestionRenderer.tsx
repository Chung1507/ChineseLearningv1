import { Flex, Input, Radio, Typography } from 'antd'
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

const renderers = {
  SINGLE_CHOICE: SingleChoiceQuestion,
  HANZI_INPUT: HanziInputQuestion,
  PINYIN_INPUT: PinyinInputQuestion,
}

export function QuestionRenderer(props: QuestionProps) {
  const Renderer = renderers[props.content.type]
  return (
    <Flex vertical gap={16}>
      <Typography.Title level={2} className="practice-prompt">{props.content.text}</Typography.Title>
      {Renderer ? <Renderer {...props} /> : <Typography.Text>Loại câu hỏi này chưa được hỗ trợ.</Typography.Text>}
    </Flex>
  )
}

