const PARTICIPANT_KEY = 'krikbuzz-live:demo-participant'
const VALID_PARTICIPANT_ID = /^local-[A-Za-z0-9_-]{1,58}$/

export function getOrCreateLocalParticipantId(storage, createId) {
  const existing = storage.getItem(PARTICIPANT_KEY)
  if (existing && VALID_PARTICIPANT_ID.test(existing)) return existing

  const participantId = `local-${createId()}`
  if (!VALID_PARTICIPANT_ID.test(participantId)) {
    throw new Error('Could not create a valid local participant ID.')
  }
  storage.setItem(PARTICIPANT_KEY, participantId)
  return participantId
}
