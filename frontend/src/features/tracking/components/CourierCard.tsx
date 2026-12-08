import { useState } from 'react';
import { courierCardMode, initialOf, telHref, vehicleSummary } from '../courierCard';
import type { CourierPublicInfo, OwnerCourier, ParcelStatus } from '../types';

function Avatar({ name, photoUrl }: { name: string; photoUrl: string | null }) {
  const [failed, setFailed] = useState(false);
  if (photoUrl && !failed) {
    return (
      <img
        src={photoUrl}
        alt={`Photo of ${name}`}
        onError={() => setFailed(true)}
        className="h-14 w-14 shrink-0 rounded-full border border-ink/10 object-cover"
      />
    );
  }
  return (
    <div
      aria-hidden="true"
      className="grid h-14 w-14 shrink-0 place-items-center rounded-full bg-mint font-display text-xl font-bold text-ink"
    >
      {initialOf(name)}
    </div>
  );
}

interface Props {
  status: ParcelStatus;
  /** From the public tracking response. */
  courier: CourierPublicInfo | null | undefined;
  /** Only on the logged-in owner page: adds the full plate and the Call button. */
  owner?: OwnerCourier | null;
}

/** Courier section of the tracking page. Shared by the public and the owner page. */
export default function CourierCard({ status, courier, owner }: Props) {
  const mode = courierCardMode(status, courier);

  if (mode === 'hidden') return null;

  if (mode === 'unassigned') {
    return (
      <section
        aria-label="Courier"
        className="rounded-2xl border border-dashed border-ink/15 bg-mist/60 p-5 text-sm text-ink/70"
      >
        <h2 className="font-display text-base font-bold text-ink">Courier isn’t assigned yet</h2>
        <p className="mt-1">We’ll show your courier’s details here once one is assigned.</p>
      </section>
    );
  }

  if (mode === 'finished') {
    const verb = status === 'FAILED' ? 'Delivery attempted by' : 'Delivered by';
    return (
      <section aria-label="Courier" className="rounded-2xl border border-ink/10 bg-white px-5 py-3 text-sm text-ink/70 shadow-sm">
        {verb} <span className="font-semibold text-ink">{courier?.displayName}</span>
      </section>
    );
  }

  // active
  const info = courier as CourierPublicInfo;
  const name = owner?.displayName ?? info.displayName;
  const photo = owner?.photoUrl ?? info.photoUrl;
  const vehicle = vehicleSummary(owner ?? info);
  const plate = owner?.plateNumber ?? info.plateMasked;
  const line =
    status === 'CREATED'
      ? 'Courier assigned, on the way to pick up your parcel'
      : status === 'OUT_FOR_DELIVERY'
        ? 'Out for delivery with your courier'
        : 'Your parcel is with your courier';

  return (
    <section aria-label="Courier" className="rounded-2xl border border-ink/10 bg-white p-5 shadow-sm">
      <h2 className="mb-3 font-display text-xl font-bold text-ink">Your courier</h2>
      <div className="flex items-center gap-4">
        <Avatar name={name} photoUrl={photo} />
        <div className="min-w-0 flex-1">
          <div className="truncate text-base font-semibold text-ink">{name}</div>
          <div className="text-xs text-ink/60">{line}</div>
        </div>
      </div>

      {(vehicle || plate) && (
        <dl className="mt-4 grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
          {vehicle && (
            <div className="min-w-0">
              <dt className="text-xs text-ink/50">Vehicle</dt>
              <dd className="mt-0.5 truncate font-semibold text-ink">{vehicle}</dd>
            </div>
          )}
          {plate && (
            <div className="min-w-0">
              <dt className="text-xs text-ink/50">Plate number</dt>
              <dd className="mt-0.5 truncate font-mono text-[13px] font-semibold text-ink">{plate}</dd>
            </div>
          )}
        </dl>
      )}

      {owner?.canCall && owner.phone && (
        <a
          href={telHref(owner.phone)}
          className="mt-4 flex w-full items-center justify-center gap-2 rounded-xl bg-coral px-4 py-3 text-sm font-semibold text-white shadow-lg shadow-coral/20 transition hover:bg-coral/90"
        >
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
            <path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1 1 .4 1.9.7 2.8a2 2 0 0 1-.5 2.1L8.1 9.9a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.8.7a2 2 0 0 1 1.7 2z" />
          </svg>
          Call {name}
        </a>
      )}
    </section>
  );
}
