import { useEffect, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { getTracking, isMockMode, isNotFound } from './api';
import type { TrackingResult, TrackingUpdateMessage } from './types';

export type TrackingError = 'not-found' | 'failed' | null;

/** While the parcel is not finished, re-check now and then: assigning a courier sends no WebSocket message. */
export const COURIER_REFRESH_MS = 30_000;

function isFinal(status: TrackingResult['status']): boolean {
  return status === 'DELIVERED' || status === 'CANCELLED';
}

/** Keeps the current object when nothing changed, so the page does not re-render for nothing. */
function keepIfSame(prev: TrackingResult | null, next: TrackingResult): TrackingResult {
  return prev && JSON.stringify(prev) === JSON.stringify(next) ? prev : next;
}

function applyUpdate(current: TrackingResult, msg: TrackingUpdateMessage): TrackingResult {
  const alreadyThere = current.timeline.some(
    (e) => e.status === msg.status && e.changedAt === msg.changedAt,
  );
  if (alreadyThere) return current;
  return {
    ...current,
    status: msg.status,
    timeline: [...current.timeline, { status: msg.status, changedAt: msg.changedAt }],
  };
}

/**
 * Loads the parcel timeline once through REST, then keeps it live through
 * STOMP over WebSocket (endpoint /ws, topic /topic/tracking/{trackingNumber}).
 * Reusable by the customer parcel detail page.
 */
export function useLiveTracking(trackingNumber: string) {
  const [data, setData] = useState<TrackingResult | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<TrackingError>(null);
  const [live, setLive] = useState(false);

  // 1. Initial load
  useEffect(() => {
    if (!trackingNumber) {
      setLoading(false); // nothing to load (invalid tracking number)
      return;
    }
    let cancelled = false;
    setLoading(true);
    setError(null);
    setData(null);

    getTracking(trackingNumber)
      .then((result) => {
        if (!cancelled) setData(result);
      })
      .catch((e: unknown) => {
        if (!cancelled) setError(isNotFound(e) ? 'not-found' : 'failed');
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [trackingNumber]);

  // 2. Re-check while the parcel is active, so a newly assigned courier (or a change of courier)
  //    shows up without a status change.
  const status = data?.status;
  useEffect(() => {
    if (!trackingNumber || !status || isFinal(status) || isMockMode()) return;
    const timer = window.setInterval(() => {
      getTracking(trackingNumber)
        .then((result) => setData((prev) => keepIfSame(prev, result)))
        .catch(() => undefined);
    }, COURIER_REFRESH_MS);
    return () => window.clearInterval(timer);
  }, [trackingNumber, status]);

  // 3. Live updates
  useEffect(() => {
    if (!trackingNumber || isMockMode()) return; // no WebSocket in mock mode
    const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws';
    const topic = `/topic/tracking/${trackingNumber}`;

    const client = new Client({
      brokerURL: `${scheme}://${window.location.host}/ws`,
      reconnectDelay: 5_000,
      onConnect: () => {
        setLive(true);
        client.subscribe(topic, (frame) => {
          try {
            const msg = JSON.parse(frame.body) as TrackingUpdateMessage;
            setData((prev) => (prev ? applyUpdate(prev, msg) : prev));
          } catch {
            // ignore malformed message
            return;
          }
          // The message carries no courier details (anyone may subscribe), so reload them over REST.
          getTracking(trackingNumber)
            .then((result) => setData((prev) => keepIfSame(prev, result)))
            .catch(() => undefined);
        });
        // Re-sync after (re)connecting so no update is missed.
        getTracking(trackingNumber)
          .then((result) => setData((prev) => keepIfSame(prev, result)))
          .catch(() => undefined);
      },
      onWebSocketClose: () => setLive(false),
      onStompError: () => setLive(false),
    });

    client.activate();
    return () => {
      setLive(false);
      void client.deactivate();
    };
  }, [trackingNumber]);

  return { data, loading, error, live };
}