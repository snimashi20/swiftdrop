import { useEffect, useState } from 'react';
import CourierCard from './CourierCard';
import DeliveryEstimate from './DeliveryEstimate';
import ShipmentInfoBar from './ShipmentInfoBar';
import StatusTimeline from './StatusTimeline';
import TrackingMap from './TrackingMap';
import { TRACKING_NUMBER_REGEX } from '../statusMeta';
import { useEta } from '../useEta';
import { useLiveTracking } from '../useLiveTracking';
import { useMediaQuery } from '../useMediaQuery';
import { useOwnerCourier } from '../useOwnerCourier';

/**
 * Everything below the page title for one parcel: details bar, a progress strip across the top
 * (vertical list on phones), then the courier card and estimate on the left with the live map beside them.
 * Shared by the public tracking page and the customer parcel detail page.
 */
export default function LiveParcelView({
  trackingNumber,
  ownerView = false,
}: {
  trackingNumber: string;
  /** True only on the logged-in customer page: adds the full plate and the Call button. */
  ownerView?: boolean;
}) {
  const valid = TRACKING_NUMBER_REGEX.test(trackingNumber);
  const { data, loading, error, live } = useLiveTracking(valid ? trackingNumber : '');
  const eta = useEta(valid ? trackingNumber : '', data?.status);
  const ownerCourier = useOwnerCourier(
    valid ? trackingNumber : '',
    ownerView,
    data?.status,
    data?.courier?.displayName,
  );
  const [expanded, setExpanded] = useState(false);
  const wide = useMediaQuery('(min-width: 768px)'); // horizontal strip needs room for 5 labels

  useEffect(() => {
    if (!expanded) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setExpanded(false);
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [expanded]);

  return (
    <>
      {!valid && (
        <div role="alert" className="rounded-2xl border border-amber-200 bg-amber-50 p-4 text-amber-900">
          That isn’t a valid tracking number. Tracking numbers look like SD7K2M9QX4LP.
        </div>
      )}

      {valid && loading && <p className="text-ink/60">Loading…</p>}

      {error === 'not-found' && (
        <div role="alert" className="rounded-2xl border border-amber-200 bg-amber-50 p-4 text-amber-900">
          We couldn’t find a parcel with this tracking number. Please check it and try again.
        </div>
      )}

      {error === 'failed' && (
        <div role="alert" className="rounded-2xl border border-red-200 bg-red-50 p-4 text-red-800">
          Tracking is temporarily unavailable. Please try again in a moment.
        </div>
      )}

      {data && (
        <div className="space-y-3">
          <ShipmentInfoBar data={data} />

          {/* Progress strip across the top on tablets and wider. */}
          {wide && (
            <section aria-label="Shipment progress" className="rounded-2xl border border-ink/10 bg-white px-5 py-5 shadow-sm sm:px-8">
              <StatusTimeline status={data.status} timeline={data.timeline} eta={eta} orientation="horizontal" showHistory={false} />
            </section>
          )}

          {/* Left: courier card, then the estimate. Right: the map card, stretched to the same height
              as the left side so both columns end together. On phones the progress list comes first. */}
          <div className="grid gap-4 lg:grid-cols-[minmax(19rem,25rem)_minmax(0,1fr)] lg:items-stretch">
            <div className="flex flex-col gap-4">
              {!wide && (
                <section aria-label="Shipment progress" className="rounded-2xl border border-ink/10 bg-white p-5 shadow-sm sm:p-6">
                  <h2 className="mb-4 font-display text-xl font-bold text-ink">Shipment progress</h2>
                  <StatusTimeline status={data.status} timeline={data.timeline} eta={eta} orientation="vertical" />
                </section>
              )}
              <CourierCard status={data.status} courier={data.courier} owner={ownerView ? ownerCourier : null} />
              {eta && <DeliveryEstimate eta={eta} compact />}
            </div>

            <section
              aria-label="Live tracking"
              className={
                expanded
                  ? 'fixed inset-0 z-[2000] flex flex-col bg-white'
                  : 'flex min-h-[26rem] flex-col overflow-hidden rounded-2xl border border-ink/10 bg-white shadow-sm'
              }
            >
              <div className="flex items-center justify-between gap-3 border-b border-ink/10 px-5 py-3">
                <div className="flex items-center gap-3">
                  <h2 className="font-display text-xl font-bold text-ink">Live tracking</h2>
                  <span className="flex items-center gap-1.5 text-xs text-ink/60" aria-live="polite">
                    <span className={`h-2 w-2 rounded-full ${live ? 'bg-green-500' : 'bg-ink/20'}`} />
                    {live ? 'Live' : 'Connecting…'}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={() => setExpanded((v) => !v)}
                  className="rounded-xl border border-ink/10 bg-white px-4 py-2.5 text-sm font-semibold text-ink transition hover:bg-mist"
                >
                  {expanded ? 'Close full map' : 'View full map'}
                </button>
              </div>
              <div className="relative min-h-[20rem] flex-1">
                <div className="absolute inset-0">
                  <TrackingMap
                    pickupCity={data.pickupCity}
                    dropoffCity={data.dropoffCity}
                    status={data.status}
                    timeline={data.timeline}
                    live={live}
                    expanded={expanded}
                  />
                </div>
              </div>
              <p className="border-t border-ink/10 px-5 py-2 text-xs text-ink/50">
                The truck position is estimated from the parcel status.
              </p>
            </section>
          </div>
        </div>
      )}
    </>
  );
}
