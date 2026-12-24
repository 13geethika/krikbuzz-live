const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/
const HAS_LETTER_PATTERN = /\p{L}/u
const HAS_ALNUM_PATTERN = /[\p{L}\p{N}]/u
const VALID_BUCKETS = new Set(['0', '1', '2'])
const textEncoder = new TextEncoder()

export function utf8ByteLength(value) {
  return textEncoder.encode(String(value ?? '')).length
}

export function validateName(value) {
  const trimmed = String(value ?? '').trim()
  if (!trimmed) return 'Display name is required.'
  if (trimmed.length < 2) return 'Display name must be at least 2 characters.'
  if (trimmed.length > 80) return 'Display name must be 80 characters or fewer.'
  if (!HAS_LETTER_PATTERN.test(trimmed)) return 'Display name must contain at least one letter.'
  return null
}

export function validateEmail(value) {
  const trimmed = String(value ?? '').trim()
  if (!trimmed) return 'Email address is required.'
  if (trimmed.length > 255) return 'Email address must be 255 characters or fewer.'
  if (!EMAIL_PATTERN.test(trimmed)) return 'Enter a valid email address (for example, you@example.com).'
  return null
}

export function validatePassword(value, { isSignup = false } = {}) {
  const raw = String(value ?? '')
  if (!raw) return 'Password is required.'
  if (isSignup && !raw.trim()) return 'Password cannot be only spaces.'
  if (isSignup && raw.length < 8) return 'Password must be at least 8 characters.'
  if (utf8ByteLength(raw) > 72) return 'Password must be 72 bytes or fewer.'
  return null
}

export function validateQuestion(value) {
  const trimmed = String(value ?? '').trim()
  if (!trimmed) return 'Enter a question before asking.'
  if (trimmed.length < 3 || !HAS_ALNUM_PATTERN.test(trimmed)) {
    return 'Enter a meaningful question (at least 3 characters).'
  }
  if (trimmed.length > 500) return 'Question must be 500 characters or fewer.'
  return null
}

export function validateChatMessage(value) {
  const trimmed = String(value ?? '').trim()
  if (!trimmed) return 'Enter a message before posting.'
  if (trimmed.length > 500) return 'Message must be 500 characters or fewer.'
  return null
}

export function validateRunBucket(value) {
  if (!VALID_BUCKETS.has(String(value))) {
    return 'Choose a valid runs bucket: 0–5, 6–10, or 11+.'
  }
  return null
}
