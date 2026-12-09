export type ParcelStatus =
  | 'CREATED'
  | 'PICKED_UP'
  | 'IN_TRANSIT'
  | 'OUT_FOR_DELIVERY'
  | 'DELIVERED'
  | 'FAILED'
  | 'CANCELLED';

export interface TimelineEntry {
  status: ParcelStatus;
  changedAt: string; // ISO-8601
  note?: string | null;
}

export type CourierVehicleType = 'BICYCLE' | 'MOTORBIKE' | 'THREE_WHEELER' | 'CAR' | 'VAN';

/** Courier details on the public page: no phone, no surname, masked plate. */
export interface CourierPublicInfo {
  displayName: string; // e.g. "Kasun P."
  photoUrl: string | null; // null -> default avatar
  vehicleType: CourierVehicleType | null;
  vehicleModel: string | null;
  vehicleColor: string | null;
  plateMasked: string | null; // e.g. "BCD-48••"
  active: boolean; // false once the parcel is delivered or failed: only the name is filled
}

/** Response of GET /api/v1/parcels/{trackingNumber}/courier. Owner only: carries the phone. */
export interface OwnerCourier {
  displayName: string;
  photoUrl: string | null;
  vehicleType: CourierVehicleType | null;
  vehicleModel: string | null;
  vehicleColor: string | null;
  plateNumber: string | null; // full plate
  phone: string | null; // null when canCall is false
  canCall: boolean;
}

/** Response of GET /api/v1/tracking/{trackingNumber}. Public: no personal data. */
export interface TrackingResult {
  trackingNumber: string;
  status: ParcelStatus;
  receiverName: string; // short form, e.g. "N. Perera"
  pickupCity: string;
  dropoffCity: string;
  timeline: TimelineEntry[];
  courier?: CourierPublicInfo | null; // null/absent: no courier assigned yet (or cancelled)
}

/** Message pushed to /topic/tracking/{trackingNumber}. */
export interface TrackingUpdateMessage {
  trackingNumber: string;
  status: ParcelStatus;
  changedAt: string;
}

export interface EtaStep {
  status: ParcelStatus;
  expectedAt: string | null; // still ahead
  actualAt: string | null; // already reached
}

/** Response of GET /api/v1/tracking/{trackingNumber}/eta. Public: times only. */
export interface EtaResult {
  trackingNumber: string;
  status: ParcelStatus;
  sameDistrict: boolean;
  windowFrom: string | null; // null once the parcel is finished
  windowTo: string | null;
  latestDeliveryBy: string | null;
  delayed: boolean;
  delayMinutes: number;
  steps: EtaStep[];
}
