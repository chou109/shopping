import test from 'node:test'
import assert from 'node:assert/strict'
import { workspaceForRoles } from '../src/utils/workspaceRoles.mjs'

test('role assignment preview respects disabled roles and the server login precedence', () => {
  const roles = ['common', 'shang', 'admin', 'custom'].map((roleKey, roleId) => ({ roleKey, roleId, status: '0' }))
  assert.equal(workspaceForRoles(roles, [3]), 'none')
  assert.equal(workspaceForRoles(roles, [0, 3]), 'user')
  assert.equal(workspaceForRoles(roles, [0, 1]), 'merchant')
  assert.equal(workspaceForRoles(roles, [0, 1, 2]), 'admin')
  roles[2].status = '1'
  assert.equal(workspaceForRoles(roles, [0, 1, 2]), 'merchant')
  assert.equal(workspaceForRoles(roles, []), 'none')
})
