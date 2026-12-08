const HTML_ESCAPES = {
  '&': '&amp;',
  '<': '&lt;',
  '>': '&gt;',
  '"': '&quot;',
  "'": '&#39;'
}

export function formatChatMessage(content) {
  if (!content) return ''

  return String(content)
    .replace(/[&<>"']/g, character => HTML_ESCAPES[character])
    .replace(/\n/g, '<br>')
    .replace(/【(.*?)】/g, '<strong class="highlight">【$1】</strong>')
    .replace(/价格：\s*(\d+(\.\d{1,2})?)元/g, '价格：<span class="price">$1元</span>')
}

// Render the small Markdown subset used by assistant replies without accepting raw HTML or model-generated URLs.
export function formatAssistantMessage(content, sources = []) {
  const blocks = []
  let listType = ''
  const closeList = () => {
    if (listType) blocks.push(`</${listType}>`)
    listType = ''
  }
  const allowedCitations = new Set(sources.filter(source => source.cited).map(source => String(source.citationNumber)))
  const inline = text => text
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    .replace(/【资料(\d+)】/g, (marker, number) =>
      allowedCitations.has(number) ? `<strong class="assistant-citation">${marker}</strong>` : '')
  const lines = String(content || '').replace(/[&<>"']/g, character => HTML_ESCAPES[character]).split(/\r?\n/)
  const isTableRow = line => /^\s*\|.+\|\s*$/.test(line || '')
  const isTableDivider = line => isTableRow(line) && line.trim().slice(1, -1).split('|')
    .every(cell => /^\s*:?-{3,}:?\s*$/.test(cell))
  const tableRow = (line, tag) => `<tr>${line.trim().slice(1, -1).split('|')
    .map(cell => `<${tag}>${inline(cell.trim())}</${tag}>`).join('')}</tr>`
  for (let index = 0; index < lines.length; index++) {
    const line = lines[index]
    if (isTableRow(line) && isTableDivider(lines[index + 1])) {
      closeList()
      blocks.push(`<div class="assistant-table"><table><thead>${tableRow(line, 'th')}</thead><tbody>`)
      index += 2
      while (isTableRow(lines[index])) blocks.push(tableRow(lines[index++], 'td'))
      blocks.push('</tbody></table></div>')
      index--
      continue
    }
    const item = line.match(/^\s*([-*]|\d+[.)])\s+(.+)/)
    if (item) {
      const type = /^\d/.test(item[1]) ? 'ol' : 'ul'
      if (type !== listType) {
        closeList()
        blocks.push(`<${type}>`)
        listType = type
      }
      blocks.push(`<li>${inline(item[2])}</li>`)
      continue
    }
    closeList()
    const heading = line.match(/^#{1,6}\s+(.+)/)
    if (heading) blocks.push(`<h3>${inline(heading[1])}</h3>`)
    else if (line.trim()) blocks.push(`<p>${inline(line)}</p>`)
  }
  closeList()
  return blocks.join('')
}
