import { useEffect, useState } from "react";
import { MapPin } from "lucide-react";
import { Link } from "react-router-dom";
import { getApiErrorMessage } from "../../../lib/api";
import { shipmentPath } from "../../tracking/paths";
import { assignedParcelsApi } from "../assigned";
import type { AssignedParcel } from "../assigned";
import type { CourierWorkload } from "../types";
import { Modal } from "./Modal";

const statusLabel = (status: string) =>
  status.replace(/_/g, " ").toLowerCase().replace(/^\w/, (c) => c.toUpperCase());

/** A courier's deliveries still on their way, each with a Track button. */
export function CourierDeliveriesDialog({ courier, onClose }: { courier: CourierWorkload; onClose: () => void }) {
  const [parcels, setParcels] = useState<AssignedParcel[] | null>(null);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    assignedParcelsApi
      .list({ courierId: courier.courierProfileId, activeOnly: true, page: 0, size: 50 })
      .then((page) => {
        if (!cancelled) setParcels(page.content);
      })
      .catch((err: unknown) => {
        if (!cancelled) setError(getApiErrorMessage(err, "We couldn't load this courier's deliveries."));
      });
    return () => {
      cancelled = true;
    };
  }, [courier.courierProfileId]);

  return (
    <Modal title={`${courier.courierName ?? "Courier"}'s deliveries`} onClose={onClose}>
      {error && <p className="rounded-lg bg-coral/10 px-3 py-2 text-sm text-coral">{error}</p>}
      {!error && parcels === null && <p className="text-sm text-ink/50">Loading deliveries…</p>}
      {parcels && parcels.length === 0 && (
        <p className="rounded-xl border border-dashed border-ink/20 p-4 text-sm text-ink/55">
          No deliveries in progress for this courier.
        </p>
      )}
      {parcels && parcels.length > 0 && (
        <ul className="divide-y divide-ink/10 rounded-xl border border-ink/10">
          {parcels.map((parcel) => (
            <li key={parcel.id} className="flex items-center justify-between gap-3 p-3">
              <div className="min-w-0">
                <p className="font-mono text-[13px] font-semibold">{parcel.trackingNumber}</p>
                <p className="truncate text-xs text-ink/55">
                  {parcel.pickupCity ?? "—"} → {parcel.dropoffCity ?? "—"} · {statusLabel(parcel.status)}
                </p>
              </div>
              <Link
                to={shipmentPath(parcel.trackingNumber)}
                aria-label={`Track ${parcel.trackingNumber}`}
                className="inline-flex shrink-0 items-center gap-1.5 rounded-lg border border-ink/15 px-3 py-1.5 text-xs font-semibold transition hover:bg-ink hover:text-white"
              >
                <MapPin size={13} />
                Track
              </Link>
            </li>
          ))}
        </ul>
      )}
    </Modal>
  );
}
