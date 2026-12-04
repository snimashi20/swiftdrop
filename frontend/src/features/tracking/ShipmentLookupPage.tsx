import { useEffect, useState } from 'react';
import { ArrowUpRight } from 'lucide-react';
import { Link } from 'react-router-dom';
import { getApiErrorMessage } from '../../lib/api';
import { useAuth } from '../auth/AuthContext';
import { listParcels } from '../parcels/parcels.api';
import type { ParcelDetail } from '../parcels/parcels.api';
import PageHeader from './components/PageHeader';
import TrackSearchForm from './components/TrackSearchForm';
import TrackingTips from './components/TrackingTips';
import { shipmentPath } from './paths';
import { STATUS_BADGE, STATUS_LABEL } from './statusMeta';

const RECENT_COUNT = 5;

/** Logged-in tracking lookup (/shipments): keeps the sidebar and top bar. */
export default function ShipmentLookupPage() {
  const { user } = useAuth();
  const isCustomer = user?.role === 'CUSTOMER';
  const [recent, setRecent] = useState<ParcelDetail[] | null>(null);
  const [error, setError] = useState('');

  // Customers get their own latest parcels as one-click shortcuts.
  useEffect(() => {
    if (!isCustomer) return;
    let cancelled = false;
    listParcels(0)
      .then((page) => {
        if (!cancelled) setRecent((page?.content ?? []).slice(0, RECENT_COUNT));
      })
      .catch((err: unknown) => {
        if (!cancelled) setError(getApiErrorMessage(err, 'We couldn’t load your recent parcels.'));
      });
    return () => {
      cancelled = true;
    };
  }, [isCustomer]);

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Parcel tracking"
        title="Track a parcel"
        subtitle="Enter a tracking number, or pick one of your recent parcels"
      />
      <div className="grid gap-6 lg:grid-cols-[1.4fr_1fr] lg:items-start">
        <div className="space-y-6">
          <section className="rounded-2xl border border-ink/10 bg-white p-6 shadow-sm sm:p-8">
            <h2 className="font-display text-2xl font-bold text-ink">Where is the parcel?</h2>
            <p className="mb-6 mt-1 text-sm text-ink/55">Type the tracking number to see live status and the route.</p>
            <TrackSearchForm buildPath={shipmentPath} />
          </section>

          {isCustomer && (
            <section className="rounded-2xl border border-ink/10 bg-white p-5 shadow-sm sm:p-6">
              <div className="flex items-center justify-between border-b border-ink/10 pb-4">
                <div>
                  <h2 className="font-display text-2xl font-bold text-ink">Your recent parcels</h2>
                  <p className="mt-1 text-sm text-ink/50">Tap one to open its live tracking</p>
                </div>
                <Link to="/parcels" className="text-sm font-semibold text-coral hover:underline">
                  View all
                </Link>
              </div>
              {error && <p className="pt-4 text-sm text-red-600">{error}</p>}
              {!error && recent === null && <p className="pt-4 text-sm text-ink/50">Loading your parcels…</p>}
              {recent && recent.length === 0 && (
                <p className="pt-4 text-sm text-ink/55">You have not booked any parcels yet.</p>
              )}
              {recent && recent.length > 0 && (
                <ul className="divide-y divide-ink/10">
                  {recent.map((parcel) => (
                    <li key={parcel.id} className="flex items-center justify-between gap-3 py-4">
                      <div className="min-w-0 space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <Link
                            to={shipmentPath(parcel.trackingNumber)}
                            className="font-mono text-sm font-bold text-coral hover:underline"
                          >
                            {parcel.trackingNumber}
                          </Link>
                          <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${STATUS_BADGE[parcel.status]}`}>
                            {STATUS_LABEL[parcel.status]}
                          </span>
                        </div>
                        <p className="truncate text-xs text-ink/55">
                          <span className="font-medium text-ink">To:</span> {parcel.receiverName} ·{' '}
                          {parcel.dropoff.city}, {parcel.dropoff.district}
                        </p>
                      </div>
                      <Link
                        to={shipmentPath(parcel.trackingNumber)}
                        aria-label={`Track ${parcel.trackingNumber}`}
                        className="inline-flex shrink-0 items-center justify-center rounded-lg border border-ink/10 bg-white p-2 text-ink/70 transition hover:bg-ink hover:text-white"
                      >
                        <ArrowUpRight size={16} />
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          )}
        </div>
        <TrackingTips />
      </div>
    </div>
  );
}
