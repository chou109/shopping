export const GOGO_HANDOFF_STORAGE_KEY = 'gogo-human-handoff-v1'

export function getGogoHandoffReplyStatus(messages) {
  if (!Array.isArray(messages)) return ''
  let handoffIndex = -1
  for (let index = messages.length - 1; index >= 0; index--) {
    const message = messages[index]
    if (Number(message?.senderType) === 1
      && typeof message.content === 'string'
      && message.content.trim().startsWith('逛逛转人工咨询')) {
      handoffIndex = index
      break
    }
  }
  if (handoffIndex < 0) return ''
  return messages.slice(handoffIndex + 1).some(message => Number(message?.senderType) === 2) ? 'replied' : 'waiting'
}

export function createGogoHandoffContext(chatMessages, selectedAnswer = null, product = null) {
  if (!Array.isArray(chatMessages)) return null
  const selectedIndex = chatMessages.indexOf(selectedAnswer)
  let userIndex = -1
  for (let index = selectedIndex >= 0 ? selectedIndex - 1 : chatMessages.length - 1; index >= 0; index--) {
    if (chatMessages[index]?.type === 'user' && typeof chatMessages[index].content === 'string') {
      userIndex = index
      break
    }
  }
  const user = chatMessages[userIndex]
  const name = user ? user.productName : product?.name
  const productName = typeof name === 'string' ? name.trim().slice(0, 80) : ''
  if (userIndex < 0 && !productName) return null
  const hasAnswerText = message => message?.type === 'ai' && typeof message.content === 'string' && message.content.trim()
  const answer = hasAnswerText(selectedAnswer) ? selectedAnswer : chatMessages.slice(userIndex + 1).find(hasAnswerText)
  return {
    productName,
    question: user?.content.trim().slice(0, 1000) || '',
    answer: answer?.content.trim().slice(0, 2000) || '',
    sources: Array.isArray(answer?.sources)
      ? answer.sources.slice(0, 3).map(source => String(source?.title || '').trim().slice(0, 120)).filter(Boolean)
      : []
  }
}

export function formatGogoHandoffDraft(context) {
  const question = typeof context?.question === 'string' ? context.question.trim() : ''
  const productName = typeof context?.productName === 'string' ? context.productName.trim() : ''
  if (!question && !productName) return ''
  const sections = [
    '逛逛转人工咨询',
    productName ? `咨询商品：${productName}` : '',
    question ? `我的问题：${question}` : '我想咨询：',
    Array.isArray(context.sources) && context.sources.length ? `参考资料：${context.sources.filter(Boolean).slice(0, 3).join('、')}` : '',
    typeof context.answer === 'string' && context.answer.trim() ? `逛逛答复：${context.answer.trim()}` : ''
  ].filter(Boolean)
  const draft = sections.join('\n')
  return draft.length <= 500 ? draft : `${draft.slice(0, 499)}…`
}
