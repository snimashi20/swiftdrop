import type { CourierPublicInfo, ParcelStatus } from './types';

/**
 * What the courier section of the tracking page shows.
 *  - unassigned: "Courier isn't assigned yet" placeholder
 *  - active: full card (photo, vehicle, plate; Call button for the owner)
 *  - finished: one line, "Delivered by Kasun P."
 *  - hidden: nothing (cancelled, or a finished parcel without a courier record)
 */
export type CourierCardMode = 'unassigned' | 'active' | 'finished' | 'hidden';

export function courierCardMode(status: ParcelStatus, courier: CourierPublicInfo | null | undefined): CourierCardMode {
  if (status === 'CANCELLED') return 'hidden';
  if (status === 'DELIVERED' || status === 'FAILED') return courier ? 'finished' : 'hidden';
  if (!courier) return 'unassigned';
  return courier.active ? 'active' : 'finished';
}

const VEHICLE_LABEL: Record<string, string> = {
  BICYCLE: 'Bicycle',
  MOTORBIKE: 'Motorbike',
  THREE_WHEELER: 'Three-wheeler',
  CAR: 'Car',
  VAN: 'Van',
};

export function vehicleLabel(type: string | null | undefined): string {
  return type ? (VEHICLE_LABEL[type] ?? type) : '';
}

/** "Red Honda CB125" / "Honda CB125" / "Red Motorbike" / "Motorbike" */
export function vehicleSummary(c: {
  vehicleType: string | null;
  vehicleModel: string | null;
  vehicleColor: string | null;
}): string {
  const base = c.vehicleModel?.trim() || vehicleLabel(c.vehicleType);
  return [c.vehicleColor?.trim(), base].filter(Boolean).join(' ');
}

/** Keeps only what is allowed in a tel: link. */
export function telHref(phone: string): string {
  return `tel:${phone.replace(/[^\d+]/g, '')}`;
}

/** "Kasun P." -> "K" */
export function initialOf(name: string): string {
  const first = name.trim().codePointAt(0);
  return first === undefined ? '?' : String.fromCodePoint(first).toUpperCase();
}
