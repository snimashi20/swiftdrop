/**
 * In-app tracking page for logged-in users (customer, merchant, dispatcher, admin, courier).
 * It keeps the sidebar and top bar. The public page /track/:trackingNumber has neither.
 */
export function shipmentPath(trackingNumber: string): string {
  return `/shipments/${encodeURIComponent(trackingNumber)}`;
}
