import axios from 'axios';
import { api } from '../../lib/api'; // the shared Axios client (M8)
import type { EtaResult, TrackingResult } from './types';

// DEV ONLY: open /track/SD7K2M9QX4LP?mock to preview the page without a backend.
// Remove this block when GET /api/v1/tracking/{trackingNumber} is merged.
const MOCK: TrackingResult = {
  trackingNumber: 'SD7K2M9QX4LP',
  status: 'IN_TRANSIT',
  receiverName: 'N. Perera',
  pickupCity: 'Colombo',
  dropoffCity: 'Kandy',
  timeline: [
    { status: 'CREATED', changedAt: '2026-10-28T08:00:00Z' },
    { status: 'PICKED_UP', changedAt: '2026-10-28T10:15:00Z' },
    { status: 'IN_TRANSIT', changedAt: '2026-10-28T13:40:00Z' },
  ],
};

export function isMockMode(): boolean {
  return import.meta.env.DEV && new URLSearchParams(window.location.search).has('mock');
}

export async function getTracking(trackingNumber: string): Promise<TrackingResult> {
  if (isMockMode()) {
    return { ...MOCK, trackingNumber };
  }
  const response = await api.get<TrackingResult>(`/tracking/${encodeURIComponent(trackingNumber)}`);
  return response.data;
}

/** Estimated times. Callers treat a failure as "no estimate": tracking works without it. */
export async function getEta(trackingNumber: string): Promise<EtaResult> {
  if (isMockMode()) {
    const now = Date.now();
    const at = (min: number) => new Date(now + min * 60_000).toISOString();
    return {
      trackingNumber,
      status: 'IN_TRANSIT',
      sameDistrict: false,
      windowFrom: at(150),
      windowTo: at(270),
      latestDeliveryBy: at(420),
      delayed: true,
      delayMinutes: 45,
      steps: [
        { status: 'CREATED', expectedAt: null, actualAt: at(-300) },
        { status: 'PICKED_UP', expectedAt: null, actualAt: at(-180) },
        { status: 'IN_TRANSIT', expectedAt: null, actualAt: at(-60) },
        { status: 'OUT_FOR_DELIVERY', expectedAt: at(120), actualAt: null },
        { status: 'DELIVERED', expectedAt: at(210), actualAt: null },
      ],
    };
  }
  const response = await api.get<EtaResult>(`/tracking/${encodeURIComponent(trackingNumber)}/eta`);
  return response.data;
}

export function isNotFound(error: unknown): boolean {
  return axios.isAxiosError(error) && error.response?.status === 404;
}
