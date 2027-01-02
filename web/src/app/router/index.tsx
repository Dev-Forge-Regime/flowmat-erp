import { Suspense, lazy } from 'react'
import { createBrowserRouter } from 'react-router-dom'
import { NotHereRoute } from '../../pages/start/ui/NotHereRoute'
import { StartRoute } from '../../pages/start/ui/StartRoute'
import { t } from '../../shared/i18n/t'
import { AppShell } from '../shell/AppShell'
import { AuthGuard } from './AuthGuard'
import { RouteError } from './RouteError'
import {
  preloadBillingRoute,
  preloadCashForecastRoute,
  preloadCollectionsRoute,
  preloadCreditNotePrintRoute,
  preloadExpensesRoute,
  preloadInventoryRoute,
  preloadInvoicePrintRoute,
  preloadOverviewRoute,
  preloadPartnerLedgerRoute,
  preloadPartnersRoute,
  preloadPayablesRoute,
  preloadPurchaseOrderPrintRoute,
  preloadQuotePrintRoute,
  preloadReceivablesRoute,
  preloadReminderPrintRoute,
  preloadSalesRoute,
  preloadShipmentNoteRoute,
  preloadTradeStatusRoute,
} from './routePreload'

const OverviewRoute = lazy(() => preloadOverviewRoute().then((m) => ({ default: m.OverviewRoute })))
const InventoryRoute = lazy(() => preloadInventoryRoute().then((m) => ({ default: m.InventoryRoute })))
const PartnersRoute = lazy(() => preloadPartnersRoute().then((m) => ({ default: m.PartnersRoute })))
const PurchaseOrderPrintRoute = lazy(() => preloadPurchaseOrderPrintRoute().then((m) => ({ default: m.PurchaseOrderPrintRoute })))
const SalesOrdersRoute = lazy(() => preloadSalesRoute().then((m) => ({ default: m.SalesOrdersRoute })))
const QuotePrintRoute = lazy(() => preloadQuotePrintRoute().then((m) => ({ default: m.QuotePrintRoute })))
const ShipmentNoteRoute = lazy(() => preloadShipmentNoteRoute().then((m) => ({ default: m.ShipmentNoteRoute })))
const BillingRoute = lazy(() => preloadBillingRoute().then((m) => ({ default: m.BillingRoute })))
const InvoicePrintRoute = lazy(() => preloadInvoicePrintRoute().then((m) => ({ default: m.InvoicePrintRoute })))
const CreditNotePrintRoute = lazy(() => preloadCreditNotePrintRoute().then((m) => ({ default: m.CreditNotePrintRoute })))
const ReceivablesRoute = lazy(() => preloadReceivablesRoute().then((m) => ({ default: m.ReceivablesRoute })))
const PayablesRoute = lazy(() => preloadPayablesRoute().then((m) => ({ default: m.PayablesRoute })))
const PartnerLedgerRoute = lazy(() => preloadPartnerLedgerRoute().then((m) => ({ default: m.PartnerLedgerRoute })))
const CollectionsRoute = lazy(() => preloadCollectionsRoute().then((m) => ({ default: m.CollectionsRoute })))
const ReminderPrintRoute = lazy(() => preloadReminderPrintRoute().then((m) => ({ default: m.ReminderPrintRoute })))
const TradeStatusRoute = lazy(() => preloadTradeStatusRoute().then((m) => ({ default: m.TradeStatusRoute })))
const ExpensesRoute = lazy(() => preloadExpensesRoute().then((m) => ({ default: m.ExpensesRoute })))
const CashForecastRoute = lazy(() => preloadCashForecastRoute().then((m) => ({ default: m.CashForecastRoute })))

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
      { path: '/projects/:projectId/billing/invoices/:invoiceId', element: withSuspense(<InvoicePrintRoute />) },
      { path: '/projects/:projectId/billing/invoices/:invoiceId/credit-notes/:creditNoteId', element: withSuspense(<CreditNotePrintRoute />) },
      { path: '/projects/:projectId/billing/collections/:partnerId/reminder', element: withSuspense(<ReminderPrintRoute />) },
      { path: '/projects/:projectId/billing/ledger', element: withSuspense(<PartnerLedgerRoute />) },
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
            { path: '/projects/:projectId/billing', element: withSuspense(<BillingRoute />) },
            { path: '/projects/:projectId/billing/receivables', element: withSuspense(<ReceivablesRoute />) },
            { path: '/projects/:projectId/billing/payables', element: withSuspense(<PayablesRoute />) },
            { path: '/projects/:projectId/billing/collections', element: withSuspense(<CollectionsRoute />) },
            { path: '/projects/:projectId/billing/status', element: withSuspense(<TradeStatusRoute />) },
            { path: '/projects/:projectId/billing/expenses', element: withSuspense(<ExpensesRoute />) },
            { path: '/projects/:projectId/billing/cash', element: withSuspense(<CashForecastRoute />) },
            { path: '*', element: <NotHereRoute /> },
          ],
        }],
      },
    ],
  },
] }], { basename: import.meta.env.BASE_URL.replace(/\/$/, '') || '/' })
