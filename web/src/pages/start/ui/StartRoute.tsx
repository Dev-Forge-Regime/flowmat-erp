import { useEffect, useState, useSyncExternalStore, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { ThemeModeControl } from '../../../app/providers/ThemeModeControl'
import { useLoginMutation, useLogoutMutation } from '../../../entities/auth/api/useLoginMutation'
import { refreshAccessToken, subscribeAuthChange, tokenStorage } from '../../../entities/auth/lib/authSession'
import { SessionWaiting } from '../../../entities/auth/ui/SessionWaiting'
import { useProjectsQuery } from '../../../entities/project/api/useProjectsQuery'
import { t } from '../../../shared/i18n/t'
import { errorMessage } from '../../../shared/lib/errorMessage'
import './start.css'

/** The first page: signing in with a FlowMat account, and then the projects to choose from. */
export function StartRoute() {
  const signedIn = useSyncExternalStore(subscribeAuthChange, tokenStorage.getAccess, () => null)
  const [, setEnded] = useState(false)
  const [restoring, setRestoring] = useState(() => !tokenStorage.getAccess() && tokenStorage.hasRefreshSessionHint())

  useEffect(() => {
    if (!restoring) return
    let left = false
    void refreshAccessToken().finally(() => { if (!left) setRestoring(false) })
    return () => { left = true }
  }, [restoring])

  return <main className="start-route app-page">
    <h1>{t('FlowMat ERP')}</h1>
    {signedIn ? <Projects /> : restoring ? <p>{t('Restoring session...')}</p>
      : tokenStorage.hasRefreshSessionHint() ? <SessionWaiting onEnded={() => setEnded(true)} /> : <SignIn />}
    <ThemeModeControl className="start-theme" />
  </main>
}

function SignIn() {
  const login = useLoginMutation()

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    login.mutate({ userIdOrEmail: String(form.get('user')).trim(), password: String(form.get('password')) })
  }

  return <form className="start-sign-in" onSubmit={submit}>
    <p>{t('Sign in with your FlowMat account.')}</p>
    <label>{t('User ID or email')}<input name="user" autoComplete="username" required /></label>
    <label>{t('Password')}<input name="password" type="password" autoComplete="current-password" required /></label>
    {login.isError && <p role="alert">{errorMessage(login.error, t('Could not sign in.'))}</p>}
    <button type="submit" disabled={login.isPending}>{t('Login')}</button>
    {/* FlowMat's own page: a Google or Kakao account, a new one, or a lost password. */}
    <a href={`/?next=${encodeURIComponent(import.meta.env.BASE_URL)}`}>{t('Other ways to sign in (at FlowMat)')}</a>
  </form>
}

function Projects() {
  const query = useProjectsQuery()
  const logout = useLogoutMutation()
  const projects = query.data ?? []
  return <section aria-label={t('Projects')}>
    <p>{t('This is a separate ERP with its own data. What you entered in FlowMat\'s ERP is still there, not here.')}{' '}
      <a href="/">{t('Open FlowMat')}</a></p>
    <h2>{t('Projects')}</h2>
    {query.isPending && <p>{t('Loading...')}</p>}
    {query.isError && <p role="alert">{errorMessage(query.error, t('Could not load the projects.'))}{' '}
      <button type="button" onClick={() => void query.refetch()}>{t('Try again')}</button></p>}
    {query.isSuccess && projects.length === 0 && <p>{t('You are in no project yet. Make one in FlowMat, or ask for an invitation.')}</p>}
    <ul className="start-projects">
      {projects.map((project) => <li key={project.projectId}>
        <Link to={`/projects/${encodeURIComponent(project.projectId)}/overview`}>{project.projectName}</Link>
      </li>)}
    </ul>
    <button type="button" disabled={logout.isPending} onClick={() => logout.mutate()}>{t('Logout')}</button>
  </section>
}
