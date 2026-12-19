export function appendReply(draft, reply) {
  if (typeof reply !== 'string' || !reply.trim()) return ''
  const value = draft.trim() ? draft + '\n' + reply : reply
  return value.length > 500 ? '' : value
}
