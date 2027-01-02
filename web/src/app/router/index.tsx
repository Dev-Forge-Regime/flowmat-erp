import { Suspense, lazy } from 'react'
import { createBrowserRouter } from 'react-router-dom'
import { NotHereRoute } from '../../pages/start/ui/NotHereRoute'
import { StartRoute } from '../../pages/start/ui/StartRoute'
import { t } from '../../shared/i18n/t'
import { AppShell } from '../shell/AppShell'
import { AuthGuard } from './AuthGuard'
import { RouteError } from './RouteError'
import {
  preloadInventoryRoute,
  preloadOverviewRoute,
  preloadPartnersRoute,
  preloadPurchaseOrderPrintRoute,
  preloadQuotePrintRoute,
  preloadSalesRoute,
  preloadShipmentNoteRoute,
} from './routePreload'

const OverviewRoute = lazy(() => preloadOverviewRoute().then((m) => ({ default: m.OverviewRoute })))
const InventoryRoute = lazy(() => preloadInventoryRoute().then((m) => ({ default: m.InventoryRoute })))
const PartnersRoute = lazy(() => preloadPartnersRoute().then((m) => ({ default: m.PartnersRoute })))
const PurchaseOrderPrintRoute = lazy(() => preloadPurchaseOrderPrintRoute().then((m) => ({ default: m.PurchaseOrderPrintRoute })))
const SalesOrdersRoute = lazy(() => preloadSalesRoute().then((m) => ({ default: m.SalesOrdersRoute })))
const QuotePrintRoute = lazy(() => preloadQuotePrintRoute().then((m) => ({ default: m.QuotePrintRoute })))
const ShipmentNoteRoute = lazy(() => preloadShipmentNoteRoute().then((m) => ({ default: m.ShipmentNoteRoute })))

function withSuspense(element: React.ReactNode) {
  return <Suspense fallback={<div className="workspace-loading">{t('Loading...')}</div>}>{element}</Suspense>
}

// The addresses are FlowMat's own, under the path the screens are served at.
export const router = createBrowserRouter([{ errorElement: <RouteError />, children: [
  { path: '/', element: <StartRoute /> },
  {
    element: <AuthGuard />,
    children: [
      // Printed pages stand alone, without the menu.
      { path: '/projects/:projectId/sales/shipments/:shipmentId', element: withSuspense(<ShipmentNoteRoute />) },
      { path: '/projects/:projectId/sales/orders/:salesOrderId/quote', element: withSuspense(<QuotePrintRoute />) },
      { path: '/projects/:projectId/purchase-orders/:purchaseOrderId/print', element: withSuspense(<PurchaseOrderPrintRoute />) },
      {
        element: <AppShell />,
        children: [{
          errorElement: <RouteError />,
          children: [
            { path: '/projects/:projectId/overview', element: withSuspense(<OverviewRoute />) },
            { path: '/projects/:projectId/sales', element: withSuspense(<SalesOrdersRoute />) },
            { path: '/projects/:projectId/inventory', element: withSuspense(<InventoryRoute />) },
            { path: '/projects/:projectId/partners', element: withSuspense(<PartnersRoute />) },
            { path: '*', element: <NotHereRoute /> },
          ],
        }],
      },
    ],
  },
] }], { basename: import.meta.env.BASE_URL.replace(/\/$/, '') || '/' })
