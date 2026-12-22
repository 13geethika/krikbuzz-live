import assert from 'node:assert/strict'
import test from 'node:test'
import { buildMatchWebSocketUrl } from '../src/services/websocket/websocketUrl.js'

test('upgrades a deployed HTTPS API origin to secure WebSockets', () => {
  assert.equal(
    buildMatchWebSocketUrl('demo', 'https://api.krikbuzz.example'),
    'wss://api.krikbuzz.example/ws?matchId=demo&since=0',
  )
})

test('keeps an explicit secure WebSocket origin secure', () => {
  assert.equal(
    buildMatchWebSocketUrl('demo', 'wss://api.krikbuzz.example'),
    'wss://api.krikbuzz.example/ws?matchId=demo&since=0',
  )
})

test('uses an unencrypted WebSocket for local HTTP development', () => {
  assert.equal(
    buildMatchWebSocketUrl('demo', 'http://localhost:8080'),
    'ws://localhost:8080/ws?matchId=demo&since=0',
  )
})

test('resumes the delivery stream from the supplied sequence cursor', () => {
  assert.equal(
    buildMatchWebSocketUrl('demo', 'https://api.krikbuzz.example', 123),
    'wss://api.krikbuzz.example/ws?matchId=demo&since=123',
  )
})
