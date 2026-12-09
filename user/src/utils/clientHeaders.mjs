export const buildClientHeaders = (port, client = 'user') => ({
  'X-Client-Type': client,
  'X-Client-Port': port || '80'
})
