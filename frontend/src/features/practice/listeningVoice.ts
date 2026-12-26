export function mandarinVoice() {
  if (!('speechSynthesis' in window)) return undefined
  return window.speechSynthesis.getVoices().find(voice =>
    voice.localService && /^(cmn|zh-(?:hans-|hant-)?(?:cn|sg|tw))(?:$|-)/i.test(voice.lang))
}
