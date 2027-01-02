import { Link } from 'react-router-dom'
import { t } from '../../../shared/i18n/t'

/** An address of FlowMat's ERP whose screen has not been brought over, or no address at all. */
export function NotHereRoute() {
  return <div className="app-page">
    <h1>{t('This screen is not here')}</h1>
    <p>{t('This ERP has no screens for production, quality or equipment; they are in FlowMat. The address may also be wrong.')}</p>
    <p><Link to="/">{t('Go to home')}</Link></p>
  </div>
}
