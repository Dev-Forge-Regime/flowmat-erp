/**
 * Today (YYYY-MM-DD) in the project's planning zone, as the server counts it; the browser's date when this browser cannot read the
 * zone. The rest of FlowMat's file is about equipment.
 */
export function projectToday(timeZone: string | undefined, now: Date): string {
  const format = (zone: string | undefined) =>
    new Intl.DateTimeFormat('en-CA', { timeZone: zone, year: 'numeric', month: '2-digit', day: '2-digit' }).format(now)
  try {
    return format(timeZone)
  } catch {
    return format(undefined)
  }
}
