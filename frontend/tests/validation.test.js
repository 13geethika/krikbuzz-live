import assert from 'node:assert/strict'
import test from 'node:test'
import {
  validateChatMessage,
  validateEmail,
  validateName,
  validatePassword,
  validateQuestion,
  validateRunBucket,
} from '../src/utils/validation.js'

test('validates display names', () => {
  assert.equal(validateName('Aarav Sharma'), null)
  assert.ok(validateName(''))
  assert.ok(validateName(' A '))
  assert.ok(validateName('---'))
  assert.ok(validateName('a'.repeat(81)))
})

test('validates email addresses', () => {
  assert.equal(validateEmail('fan@example.com'), null)
  assert.ok(validateEmail(''))
  assert.ok(validateEmail('not-an-email'))
  assert.ok(validateEmail('missing@domain'))
  assert.ok(validateEmail('a@b.c'))
})

test('validates passwords including BCrypt 72-byte UTF-8 limit', () => {
  assert.equal(validatePassword('StrongPass123!', { isSignup: true }), null)
  assert.ok(validatePassword('', { isSignup: false }))
  assert.ok(validatePassword('short', { isSignup: true }))
  assert.ok(validatePassword('        ', { isSignup: true }))
  assert.ok(validatePassword('a'.repeat(73), { isSignup: true }))
  assert.ok(validatePassword('🏏'.repeat(19), { isSignup: true }))
  assert.equal(validatePassword('pw', { isSignup: false }), null)
})

test('validates questions, chat messages, and run buckets', () => {
  assert.equal(validateQuestion('Who is the top scorer?'), null)
  assert.ok(validateQuestion('  '))
  assert.ok(validateQuestion('??'))
  assert.ok(validateQuestion('a'.repeat(501)))

  assert.equal(validateChatMessage('Great shot!'), null)
  assert.ok(validateChatMessage('   '))
  assert.ok(validateChatMessage('x'.repeat(501)))

  assert.equal(validateRunBucket('0'), null)
  assert.equal(validateRunBucket('1'), null)
  assert.equal(validateRunBucket('2'), null)
  assert.ok(validateRunBucket('3'))
  assert.ok(validateRunBucket(''))
})
