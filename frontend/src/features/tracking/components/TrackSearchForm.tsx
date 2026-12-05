import { useState } from 'react';
import type { FormEvent } from 'react';
import { Search } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { TRACKING_NUMBER_REGEX } from '../statusMeta';

/**
 * Tracking-number box shared by the public page and the logged-in page.
 * It only checks the format here; the server decides whether the parcel exists.
 */
export default function TrackSearchForm({ buildPath }: { buildPath: (trackingNumber: string) => string }) {
  const [value, setValue] = useState('');
  const [error, setError] = useState('');
  const navigate = useNavigate();

  const onSubmit = (e: FormEvent) => {
    e.preventDefault();
    const trackingNumber = value.trim().toUpperCase();
    if (!TRACKING_NUMBER_REGEX.test(trackingNumber)) {
      setError('Tracking numbers look like SD7K2M9QX4LP (SD + 10 letters or digits).');
      return;
    }
    setError('');
    navigate(buildPath(trackingNumber));
  };

  return (
    <form onSubmit={onSubmit} noValidate>
      <div className="flex flex-col gap-3 sm:flex-row">
        <label htmlFor="tracking-number" className="sr-only">
          Tracking number
        </label>
        <div className="relative min-w-0 flex-1">
          <Search size={18} className="pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-ink/40" />
          <input
            id="tracking-number"
            value={value}
            onChange={(e) => setValue(e.target.value)}
            placeholder="SD7K2M9QX4LP"
            autoComplete="off"
            autoCapitalize="characters"
            maxLength={12}
            className="w-full rounded-xl border border-ink/10 bg-white py-3 pl-10 pr-3 font-mono text-sm font-semibold uppercase tracking-wider outline-none transition focus:border-coral"
          />
        </div>
        <button
          type="submit"
          className="rounded-xl bg-coral px-6 py-3 text-sm font-semibold text-white shadow-lg shadow-coral/20 transition hover:bg-coral/90"
        >
          Track
        </button>
      </div>
      {error && (
        <p role="alert" className="mt-3 text-sm text-red-600">
          {error}
        </p>
      )}
    </form>
  );
}
