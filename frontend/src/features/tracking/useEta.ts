import { useEffect, useState } from 'react';
import { getEta } from './api';
import type { EtaResult, ParcelStatus } from './types';

const REFRESH_MS = 60_000;

/**
 * Loads the delivery estimate and refreshes it when the status changes and once a minute,
 * so a late parcel moves its own estimate. A failure just means "no estimate shown".
 */
export function useEta(trackingNumber: string, status: ParcelStatus | undefined): EtaResult | null {
  const [eta, setEta] = useState<EtaResult | null>(null);

  useEffect(() => {
    if (!trackingNumber || !status) return;
    let cancelled = false;
    const load = () => {
      getEta(trackingNumber)
        .then((result) => {
          if (!cancelled) setEta(result);
        })
        .catch(() => undefined);
    };
    load();
    const finished = status === 'DELIVERED' || status === 'FAILED' || status === 'CANCELLED';
    const timer = finished ? undefined : window.setInterval(load, REFRESH_MS);
    return () => {
      cancelled = true;
      if (timer) window.clearInterval(timer);
    };
  }, [trackingNumber, status]);

  // Ignore an estimate that belongs to a previously viewed parcel.
  return eta && eta.trackingNumber.toUpperCase() === trackingNumber.toUpperCase() ? eta : null;
}
