export const skillLabels = {
  VOCABULARY: 'Từ vựng',
  LISTENING: 'Nghe',
  WRITING: 'Viết',
  GRAMMAR: 'Ngữ pháp',
  READING: 'Đọc',
}

export type Skill = keyof typeof skillLabels
export const skills = Object.keys(skillLabels) as Skill[]
