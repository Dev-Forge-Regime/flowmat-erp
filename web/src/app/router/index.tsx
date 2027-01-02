import { Suspense, lazy } from 'react'
import { createBrowserRouter } from 'react-router-dom'
import { NotHereRoute } from '../../pages/start/ui/NotHereRoute'
import { StartRoute } from '../../pages/start/ui/StartRoute'
import { t } from '../../shared/i18n/t'
import { AppShell } from '../shell/AppShell'
import { AuthGuard } from './AuthGuard'
import { RouteError } from './RouteError'
import { preloadInventoryRoute, preloadOverviewRoute } from './routePreload'

const OverviewRoute = lazy(() => preloadOverviewRoute().then((m) => ({ default: m.OverviewRoute })))
const InventoryRoute = lazy(() => preloadInventoryRoute().then((m) => ({ default: m.InventoryRoute })))

function withSuspense(element: React.ReactNode) {
  return <Suspense fallback={<div className="workspace-loading">{t('Loading...')}</div>}>{element}</Suspense>
}

// The addresses are FlowMat's own, under the path the screens are served at.
export const router = createBrowserRouter([{ errorElement: <RouteError />, children: [
  { path: '/', element: <StartRoute /> },
  {
    element: <AuthGuard />,
    children: [{
      element: <AppShell />,
      children: [{
        errorElement: <RouteError />,
        children: [
          { path: '/projects/:projectId/overview', element: withSuspense(<OverviewRoute />) },
          { path: '/projects/:projectId/inventory', element: withSuspense(<InventoryRoute />) },
          { path: '*', element: <NotHereRoute /> },
        ],
      }],
    }],
  },
] }], { basename: import.meta.env.BASE_URL.replace(/\/$/, '') || '/' })
