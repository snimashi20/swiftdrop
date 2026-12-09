import { capitalize, dayLabel, formatClock, formatDelay, formatShort, minutesUntil } from '../eta';
import type { EtaResult } from '../types';

function Icon({ children }: { children: React.ReactNode }) {
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      {children}
    </svg>
  );
}

/** Arrival window, "how long from now", the latest-by promise and a late banner. */
export default function DeliveryEstimate({ eta, compact = false }: { eta: EtaResult; compact?: boolean }) {
  const delivered = eta.status === 'DELIVERED';
  const deliveredAt = eta.steps.find((s) => s.status === 'DELIVERED')?.actualAt;

  if (delivered) {
    if (!deliveredAt) return null;
    return (
      <section aria-label="Delivery estimate" className="flex items-center gap-4 rounded-2xl border border-green-200 bg-green-50 p-5">
        <div className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-green-100 text-green-800">
          <Icon><path d="M20 6L9 17l-5-5" /></Icon>
        </div>
        <div>
          <p className="text-xs font-bold uppercase tracking-[0.2em] text-green-900/70">Delivered</p>
          <p className="mt-0.5 font-display text-xl font-bold text-ink">{capitalize(formatShort(deliveredAt))}</p>
        </div>
      </section>
    );
  }

  // Failed, cancelled, or no window: the timeline already explains what happened.
  if (!eta.windowFrom || !eta.windowTo) return null;

  const sameDay = dayLabel(eta.windowFrom) === dayLabel(eta.windowTo);
  const headline = sameDay
    ? `${capitalize(dayLabel(eta.windowFrom))}, ${formatClock(eta.windowFrom)} – ${formatClock(eta.windowTo)}`
    : `${capitalize(formatShort(eta.windowFrom))} – ${formatShort(eta.windowTo)}`;

  const untilStart = minutesUntil(eta.windowFrom);
  const countdown =
    untilStart > 1 ? `Arriving in about ${formatDelay(untilStart)}` : 'Could arrive at any moment in this window';

  return (
    <section aria-label="Delivery estimate" className="overflow-hidden rounded-2xl border border-ink/10 bg-white shadow-sm">
      {eta.delayed && (
        <div role="status" className="flex items-start gap-3 border-b border-amber-200 bg-amber-50 px-5 py-3 text-amber-900">
          <span className="mt-0.5 shrink-0">
            <Icon><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></Icon>
          </span>
          <div>
            <p className="font-display text-base font-bold">Running late</p>
            <p className="text-xs leading-5">
              About {formatDelay(eta.delayMinutes)} behind the original plan. We have updated the estimate. Sorry for
              the wait.
            </p>
          </div>
        </div>
      )}

      <div className={`flex flex-col gap-4 p-5 ${compact ? '' : 'md:flex-row md:items-center md:justify-between'}`}>
        <div className="flex items-center gap-4">
          <div className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-coral/10 text-coral">
            <Icon><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></Icon>
          </div>
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.2em] text-coral">Estimated arrival</p>
            <p className={`mt-1 font-display font-bold text-ink ${compact ? 'text-lg' : 'text-xl'}`}>{headline}</p>
            <p className="mt-0.5 text-xs text-ink/55">{countdown}</p>
          </div>
        </div>

        {eta.latestDeliveryBy && (
          <div className="flex items-center gap-3 rounded-xl bg-ink px-4 py-3 text-white">
            <Icon><path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z" /><path d="M9 12l2 2 4-4" /></Icon>
            <div>
              <p className="text-[11px] text-white/70">Latest delivery by</p>
              <p className="text-sm font-semibold">{capitalize(formatShort(eta.latestDeliveryBy))}</p>
            </div>
          </div>
        )}
      </div>
    </section>
  );
}
