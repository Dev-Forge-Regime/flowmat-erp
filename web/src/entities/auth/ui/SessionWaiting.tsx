import { useEffect, useRef, useState } from 'react'
import { t } from '../../../shared/i18n/t'
import { refreshAccessToken, tokenStorage } from '../lib/authSession'

const EVERY = 10_000

/**
 * Shown in place of a screen while FlowMat cannot say whether the sign-in still holds: not the sign-in form, which looks like having
 * been signed out. It asks again by itself. Once FlowMat answers, the screen opens at the same address, or `onEnded` is called.
 */
export function SessionWaiting({ onEnded }: { onEnded: () => void }) {
  const [asking, setAsking] = useState(false)
  const ended = useRef(onEnded)
  useEffect(() => { ended.current = onEnded })

  async function ask() {
    setAsking(true)
    await refreshAccessToken()
    if (!tokenStorage.hasRefreshSessionHint()) ended.current()
    setAsking(false)
  }
  useEffect(() => {
    const timer = setInterval(() => void ask(), EVERY)
    return () => clearInterval(timer)
  }, [])

  return <div role="alert" className="error-state">
    <p>{t('FlowMat is not answering, so your sign-in cannot be checked. You are not signed out; this page opens by itself when it answers.')}</p>
    <button type="button" disabled={asking} onClick={() => void ask()}>{t('Try again')}</button>
  </div>
}
