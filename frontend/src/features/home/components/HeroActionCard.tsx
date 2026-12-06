import { useState } from "react";
import type { FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { ArrowRight, Calculator, Loader2, PackageSearch } from "lucide-react";
import { TRACKING_NUMBER_REGEX } from "../../tracking/statusMeta";
import { fetchQuote } from "../../pricing/api/pricingApi";
import type { QuoteResponse } from "../../pricing/api/pricingApi";
import { getApiErrorMessage } from "../../../lib/api";
import { DISTRICTS } from "../districts";

type Tab = "track" | "quote";

const TABS: { id: Tab; label: string; icon: typeof PackageSearch }[] = [
  { id: "track", label: "Track a parcel", icon: PackageSearch },
  { id: "quote", label: "Get a rate", icon: Calculator },
];

/**
 * The hero's primary tool: tracking lookup and an instant rate quote behind
 * two tabs. Both talk to the same public endpoints the dedicated pages use, so
 * a visitor gets a real answer without creating an account.
 */
export function HeroActionCard() {
  const [tab, setTab] = useState<Tab>("track");

  return (
    <div className="overflow-hidden rounded-2xl border border-ink/10 bg-white shadow-xl shadow-ink/10">
      <div className="flex border-b border-ink/10" role="tablist" aria-label="Quick actions">
        {TABS.map(({ id, label, icon: Icon }) => {
          const active = tab === id;
          return (
            <button
              key={id}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => setTab(id)}
              className={`flex flex-1 items-center justify-center gap-2 px-4 py-4 text-sm font-semibold transition ${
                active
                  ? "border-b-2 border-coral bg-white text-ink"
                  : "border-b-2 border-transparent bg-mist/60 text-ink/55 hover:text-ink"
              }`}
            >
              <Icon size={16} />
              {label}
            </button>
          );
        })}
      </div>
      <div className="p-6 sm:p-7">{tab === "track" ? <TrackPanel /> : <QuotePanel />}</div>
    </div>
  );
}

function TrackPanel() {
  const [value, setValue] = useState("");
  const [error, setError] = useState("");
  const navigate = useNavigate();

  const onSubmit = (e: FormEvent) => {
    e.preventDefault();
    const trackingNumber = value.trim().toUpperCase();
    if (!TRACKING_NUMBER_REGEX.test(trackingNumber)) {
      setError("Tracking numbers look like SD7K2M9QX4LP (SD + 10 letters or digits).");
      return;
    }
    setError("");
    navigate(`/track/${trackingNumber}`);
  };

  return (
    <form onSubmit={onSubmit} noValidate>
      <label htmlFor="hero-tracking-number" className="text-xs font-bold uppercase tracking-wider text-ink/50">
        Tracking number
      </label>
      <div className="mt-2 flex flex-col gap-3 sm:flex-row">
        <input
          id="hero-tracking-number"
          value={value}
          onChange={(e) => setValue(e.target.value)}
          placeholder="SD7K2M9QX4LP"
          autoComplete="off"
          autoCapitalize="characters"
          maxLength={12}
          className="min-w-0 flex-1 rounded-xl border border-ink/15 bg-white px-4 py-3.5 font-semibold uppercase tracking-wider outline-none transition focus:border-ink"
        />
        <button
          type="submit"
          className="flex items-center justify-center gap-2 rounded-xl bg-ink px-6 py-3.5 font-semibold text-white transition hover:bg-ink/90"
        >
          Track
          <ArrowRight size={18} />
        </button>
      </div>
      {error ? (
        <p role="alert" className="mt-3 text-sm text-coral">
          {error}
        </p>
      ) : (
        <p className="mt-3 text-sm text-ink/50">No account needed — the number is on your receipt.</p>
      )}
    </form>
  );
}

function QuotePanel() {
  const [pickupDistrict, setPickupDistrict] = useState("Colombo");
  const [dropoffDistrict, setDropoffDistrict] = useState("Kandy");
  const [size, setSize] = useState<"S" | "M" | "L">("M");
  const [weightKg, setWeightKg] = useState(1);
  const [quote, setQuote] = useState<QuoteResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const onSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError("");
    try {
      setQuote(await fetchQuote({ pickupDistrict, dropoffDistrict, size, weightKg }));
    } catch (err) {
      setError(getApiErrorMessage(err, "We could not price that route right now."));
      setQuote(null);
    } finally {
      setLoading(false);
    }
  };

  const selectClass =
    "w-full rounded-xl border border-ink/15 bg-white px-3 py-3 text-sm font-medium outline-none transition focus:border-ink";

  return (
    <form onSubmit={onSubmit}>
      <div className="grid gap-3 sm:grid-cols-2">
        <Field label="From">
          <select value={pickupDistrict} onChange={(e) => setPickupDistrict(e.target.value)} className={selectClass}>
            {DISTRICTS.map((d) => (
              <option key={d}>{d}</option>
            ))}
          </select>
        </Field>
        <Field label="To">
          <select value={dropoffDistrict} onChange={(e) => setDropoffDistrict(e.target.value)} className={selectClass}>
            {DISTRICTS.map((d) => (
              <option key={d}>{d}</option>
            ))}
          </select>
        </Field>
        <Field label="Parcel size">
          <select
            value={size}
            onChange={(e) => setSize(e.target.value as "S" | "M" | "L")}
            className={selectClass}
          >
            <option value="S">Small</option>
            <option value="M">Medium</option>
            <option value="L">Large</option>
          </select>
        </Field>
        <Field label="Weight (kg)">
          <input
            type="number"
            min="0.1"
            step="0.1"
            value={weightKg}
            onChange={(e) => setWeightKg(Number(e.target.value))}
            className={selectClass}
          />
        </Field>
      </div>

      <button
        type="submit"
        disabled={loading}
        className="mt-4 flex w-full items-center justify-center gap-2 rounded-xl bg-ink px-6 py-3.5 font-semibold text-white transition hover:bg-ink/90 disabled:opacity-60"
      >
        {loading ? <Loader2 size={18} className="animate-spin" /> : null}
        {loading ? "Calculating..." : "Calculate rate"}
      </button>

      {error && <p className="mt-3 text-sm text-coral">{error}</p>}

      {quote && (
        <div className="mt-4 flex items-end justify-between gap-4 rounded-xl bg-mist p-4">
          <div>
            <p className="text-xs font-bold uppercase tracking-wider text-ink/50">Estimated fee</p>
            <p className="font-display text-3xl font-bold text-ink">Rs. {quote.fee.toFixed(2)}</p>
          </div>
          <p className="pb-1 text-right text-xs text-ink/55">
            {quote.pickupZone} → {quote.dropoffZone}
            {quote.interZone && (
              <>
                <br />
                inter-zone
              </>
            )}
          </p>
        </div>
      )}
    </form>
  );
}

function Field({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <label className="block">
      <span className="mb-1.5 block text-xs font-bold uppercase tracking-wider text-ink/50">{label}</span>
      {children}
    </label>
  );
}
