// Checks firestore.rules against Firebase's emulator, over its REST interface. Run with scripts/test-firestore-rules.sh.
import assert from 'node:assert/strict'
import { test } from 'node:test'

const documents = `http://${process.env.FIRESTORE_EMULATOR_HOST}/v1/projects/demo-remind-med/databases/(default)/documents`

// The emulator takes tokens without a signature.
const base64 = (value) => Buffer.from(JSON.stringify(value)).toString('base64url')
const token = (user) => `${base64({ alg: 'none' })}.${base64({ sub: user, user_id: user, aud: 'demo-remind-med', iss: 'https://securetoken.google.com/demo-remind-med' })}.`
const headers = (user) => (user ? { Authorization: `Bearer ${token(user)}` } : {})

const write = async (user, path) =>
  (await fetch(`${documents}/${path}`, { method: 'PATCH', headers: headers(user), body: JSON.stringify({ fields: { name: { stringValue: 'Testamed' } } }) })).status
const read = async (user, path) => (await fetch(`${documents}/${path}`, { headers: headers(user) })).status

for (const kind of ['meds', 'doses']) {
  test(`a user can use their own ${kind}`, async () => {
    assert.equal(await write('anna', `users/anna/${kind}/1`), 200)
    assert.equal(await read('anna', `users/anna/${kind}/1`), 200)
    assert.equal(await read('anna', `users/anna/${kind}`), 200)
  })

  test(`nobody else can use a user's ${kind}`, async () => {
    for (const user of ['bertta', null]) {
      assert.equal(await write(user, `users/anna/${kind}/1`), 403)
      assert.equal(await read(user, `users/anna/${kind}/1`), 403)
      assert.equal(await read(user, `users/anna/${kind}`), 403)
    }
  })
}

test('nothing else can be used', async () => {
  for (const path of ['users/anna', 'users/anna/other/1', 'users/anna/meds/1/more/1', 'other/1']) assert.equal(await write('anna', path), 403, path)
})
