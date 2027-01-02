export function preloadOverviewRoute() {
  return import('../../pages/overview/ui/OverviewRoute')
}

export function preloadInventoryRoute() {
  return import('../../pages/inventory/ui/InventoryRoute')
}

export function preloadPartnersRoute() {
  return import('../../pages/partners/ui/PartnersRoute')
}

export function preloadPurchaseOrderPrintRoute() {
  return import('../../pages/inventory/ui/PurchaseOrderPrintRoute')
}

export function preloadSalesRoute() {
  return import('../../pages/sales/ui/SalesOrdersRoute')
}

export function preloadQuotePrintRoute() {
  return import('../../pages/sales/ui/QuotePrintRoute')
}

export function preloadShipmentNoteRoute() {
  return import('../../pages/sales/ui/ShipmentNoteRoute')
}
