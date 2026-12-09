import { useEffect, useState } from 'react';
import { getOwnerCourier } from './api';
import type { OwnerCourier, ParcelStatus } from './types';

/**
 * Loads the courier with phone number for the logged-in owner of the parcel.
 * Reloads when the status or the assigned courier changes. A failure or "not mine"
 * gives null, and the page keeps showing the public card without a Call button.
 */
export function useOwnerCourier(
  trackingNumber: string,
  enabled: boolean,
  status: ParcelStatus | undefined,
  courierName: string | undefined,
): OwnerCourier | null {
  const [owner, setOwner] = useState<OwnerCourier | null>(null);

  useEffect(() => {
    if (!enabled || !trackingNumber || !status || !courierName) {
      setOwner(null); // no courier yet: nothing to fetch
      return;
    }
    let cancelled = false;
    getOwnerCourier(trackingNumber)
      .then((result) => {
        if (!cancelled) setOwner(result);
      })
      .catch(() => {
        if (!cancelled) setOwner(null);
      });
    return () => {
      cancelled = true;
    };
  }, [trackingNumber, enabled, status, courierName]);

  return owner;
}
