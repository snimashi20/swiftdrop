import { useCallback, useEffect, useState } from "react";
import { MapPin, Package, Truck } from "lucide-react";
import { Link } from "react-router-dom";
import type { FormEvent } from "react";
import { getApiErrorMessage } from "../../../lib/api";
import { shipmentPath } from "../../tracking/paths";
import { dispatchApi } from "../api";
import { AssignDialog } from "../components/AssignDialog";
import { AssignedParcelsPanel } from "../components/AssignedParcelsPanel";
import { PageHeader } from "../components/PageHeader";
import type { Page, UnassignedParcel, ZoneOption } from "../types";

const PAGE_SIZE = 10;

// Today as yyyy-mm-dd in the browser's time zone: bookings cannot be in the future.
const today = () => new Date().toLocaleDateString("en-CA");

type Filters = { zoneId: string; from: string; to: string };
const NO_FILTERS: Filters = { zoneId: "", from: "", to: "" };

const inputClass =
  "w-full rounded-2xl border border-ink/15 bg-white px-4 py-3 text-sm outline-none transition placeholder:text-ink/30 focus:border-coral focus:ring-4 focus:ring-coral/10";

export function UnassignedParcelsPage() {
  const [form, setForm] = useState<Filters>(NO_FILTERS);
  const [filters, setFilters] = useState<Filters>(NO_FILTERS);
  const [page, setPage] = useState(0);
  const [data, setData] = useState<Page<UnassignedParcel> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [assigning, setAssigning] = useState<UnassignedParcel | null>(null);
  const [zones, setZones] = useState<ZoneOption[]>([]);
  const [dateError, setDateError] = useState("");
  const [view, setView] = useState<"unassigned" | "assigned">("unassigned");

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const result = await dispatchApi.unassignedParcels({
        zoneId: filters.zoneId ? Number(filters.zoneId) : undefined,
        from: filters.from || undefined,
        to: filters.to || undefined,
        page,
        size: PAGE_SIZE,
      });
      if (result.content.length === 0 && page > 0) {
        setPage(page - 1); // the last parcel of the last page was just assigned
        return;
      }
      setData(result);
    } catch (err) {
      setError(getApiErrorMessage(err, "We couldn't load the parcels. Please refresh the page."));
    } finally {
      setLoading(false);
    }
  }, [filters, page]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    dispatchApi
      .zones()
      .then(setZones)
      .catch(() => setZones([]));
  }, []);

  const applyFilters = (event: FormEvent) => {
    event.preventDefault();
    setNotice("");
    if (form.from && form.to && form.to < form.from) {
      setDateError("\"Booked until\" cannot be before \"Booked from\".");
      return;
    }
    setDateError("");
    setPage(0);
    setFilters(form);
  };

  const clearFilters = () => {
    setDateError("");
    setForm(NO_FILTERS);
    setFilters(NO_FILTERS);
    setPage(0);
  };

  const handleAssigned = (message: string) => {
    setAssigning(null);
    setNotice(message);
    void load();
  };

  const parcels = data?.content ?? [];

  return (
    <div>
      <PageHeader
        icon={view === "unassigned" ? Package : Truck}
        badges={[{ label: "Dispatcher desk" }]}
        eyebrow="Operations desk"
        title={view === "unassigned" ? "Unassigned parcels" : "Assigned parcels"}
        text={
          view === "unassigned"
            ? "Parcels that are waiting for a courier, oldest first."
            : "Parcels that already have a courier. Reassign one while it has not left the sender."
        }
      />

      <div className="mb-6 inline-flex rounded-xl border border-ink/10 bg-white p-1">
        {(["unassigned", "assigned"] as const).map((option) => (
          <button
            key={option}
            onClick={() => setView(option)}
            className={`rounded-lg px-4 py-2 text-sm font-semibold transition ${
              view === option ? "bg-ink text-white" : "text-ink/60 hover:text-ink"
            }`}
          >
            {option === "unassigned" ? "Unassigned" : "Assigned"}
          </button>
        ))}
      </div>

      {view === "assigned" ? (
        <AssignedParcelsPanel />
      ) : (
        <>

      {notice && <p className="mb-4 rounded-lg bg-mint/40 px-3 py-2 text-sm text-ink">{notice}</p>}
      {error && <p className="mb-4 rounded-lg bg-coral/10 px-3 py-2 text-sm text-coral">{error}</p>}

      <form onSubmit={applyFilters} className="mb-6 grid gap-3 rounded-3xl border border-ink/10 bg-white p-5 sm:grid-cols-4">
        <label className="block space-y-1">
          <span className="text-xs font-bold uppercase tracking-wider text-ink/60">Pickup area</span>
          <select
            className={inputClass}
            value={form.zoneId}
            onChange={(e) => setForm({ ...form, zoneId: e.target.value })}
          >
            <option value="">All areas</option>
            {zones.map((zone) => (
              <option key={zone.id} value={zone.id}>
                {zone.name} ({zone.district})
              </option>
            ))}
          </select>
        </label>
        <label className="block space-y-1">
          <span className="text-xs font-bold uppercase tracking-wider text-ink/60">Booked from</span>
          <input
            type="date"
            className={inputClass}
            value={form.from}
            max={form.to || today()}
            onChange={(e) => {
              setDateError("");
              setForm({ ...form, from: e.target.value });
            }}
          />
        </label>
        <label className="block space-y-1">
          <span className="text-xs font-bold uppercase tracking-wider text-ink/60">Booked until</span>
          <input
            type="date"
            className={inputClass}
            value={form.to}
            min={form.from || undefined}
            max={today()}
            onChange={(e) => {
              setDateError("");
              setForm({ ...form, to: e.target.value });
            }}
          />
        </label>
        <div className="flex items-end gap-2">
          <button className="rounded-xl bg-ink px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-coral">Apply</button>
          <button
            type="button"
            onClick={clearFilters}
            className="rounded-xl border border-ink/15 px-4 py-2.5 text-sm font-semibold"
          >
            Clear
          </button>
        </div>
        {dateError && <p className="rounded-lg bg-coral/10 px-3 py-2 text-sm text-coral sm:col-span-4">{dateError}</p>}
      </form>

      <section className="rounded-3xl border border-ink/10 bg-white p-6">
        {loading && !data ? (
          <p className="text-sm text-ink/50">Loading parcels…</p>
        ) : parcels.length === 0 ? (
          error ? null : (
            <p className="rounded-xl border border-dashed border-ink/20 p-6 text-sm text-ink/55">
              No parcels are waiting for a courier right now.
            </p>
          )
        ) : (
          <>
            <div className="overflow-x-auto rounded-xl border border-ink/10">
              <table className="w-full min-w-[40rem] text-left text-sm">
                <thead>
                  <tr className="border-b border-ink/10 bg-mist/60 text-xs uppercase tracking-wider text-ink/45">
                    <th className="px-4 py-3 font-semibold">Tracking no.</th>
                    <th className="px-4 py-3 font-semibold">Pickup</th>
                    <th className="px-4 py-3 font-semibold">Drop-off</th>
                    <th className="px-4 py-3 font-semibold">Parcel</th>
                    <th className="px-4 py-3 font-semibold">Booked</th>
                    <th className="px-4 py-3 font-semibold" />
                  </tr>
                </thead>
                <tbody>
                  {parcels.map((parcel) => (
                    <tr key={parcel.id} className="border-b border-ink/5 last:border-0">
                      <td className="px-4 py-3 font-mono text-[13px] font-semibold">{parcel.trackingNumber}</td>
                      <td className="px-4 py-3">
                        {parcel.pickupCity ?? "—"}
                        <span className="block text-xs text-ink/45">{parcel.pickupDistrict ?? "—"}</span>
                      </td>
                      <td className="px-4 py-3">
                        {parcel.dropoffCity ?? "—"}
                        <span className="block text-xs text-ink/45">{parcel.dropoffDistrict ?? "—"}</span>
                      </td>
                      <td className="px-4 py-3">
                        {parcel.size} · {parcel.weightKg} kg
                      </td>
                      <td className="px-4 py-3 text-ink/60">{new Date(parcel.createdAt).toLocaleDateString()}</td>
                      <td className="px-4 py-3 text-right">
                        <div className="flex justify-end gap-2">
                          <Link
                            to={shipmentPath(parcel.trackingNumber)}
                            aria-label={`Track ${parcel.trackingNumber}`}
                            className="inline-flex items-center gap-1.5 rounded-lg border border-ink/15 px-3 py-1.5 text-xs font-semibold transition hover:bg-ink hover:text-white"
                          >
                            <MapPin size={13} />
                            Track
                          </Link>
                          <button
                            onClick={() => setAssigning(parcel)}
                            className="rounded-lg bg-coral px-3 py-1.5 text-xs font-semibold text-white transition hover:bg-ink"
                          >
                            Assign
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="mt-4 flex items-center justify-between text-sm text-ink/60">
              <span>
                Page {(data?.number ?? 0) + 1} of {Math.max(data?.totalPages ?? 1, 1)} · {data?.totalElements ?? 0}{" "}
                parcels
              </span>
              <div className="flex gap-2">
                <button
                  onClick={() => setPage(page - 1)}
                  disabled={page === 0 || loading}
                  className="rounded-lg border border-ink/15 px-3 py-1.5 font-semibold disabled:opacity-40"
                >
                  Previous
                </button>
                <button
                  onClick={() => setPage(page + 1)}
                  disabled={!data || page + 1 >= data.totalPages || loading}
                  className="rounded-lg border border-ink/15 px-3 py-1.5 font-semibold disabled:opacity-40"
                >
                  Next
                </button>
              </div>
            </div>
          </>
        )}
      </section>

      {assigning && (
        <AssignDialog parcel={assigning} onClose={() => setAssigning(null)} onAssigned={handleAssigned} />
      )}
        </>
      )}
    </div>
  );
}