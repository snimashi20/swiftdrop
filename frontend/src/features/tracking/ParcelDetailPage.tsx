import { useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import LiveParcelView from './components/LiveParcelView';
import PageHeader from './components/PageHeader';

const FALLBACK_BACK: Record<string, { to: string; label: string }> = {
  CUSTOMER: { to: '/parcels', label: 'Back to my parcels' },
  MERCHANT: { to: '/merchant/orders', label: 'Back to orders' },
  ADMIN: { to: '/fleet/unassigned', label: 'Back to fleet & dispatch' },
  DISPATCHER: { to: '/fleet/unassigned', label: 'Back to fleet & dispatch' },
  COURIER: { to: '/courier/today', label: 'Back to today’s deliveries' },
};

/**
 * Logged-in parcel page (/parcels/:trackingNumber for customers, /shipments/:trackingNumber for everyone).
 * Logged-in parcel detail page /parcels/:trackingNumber with live status.
 * It reuses the same live view as the public page. When M3's owner-only parcel
 * API exists, show the extra details (addresses, fee) above the live view.
 */
export default function ParcelDetailPage() {
  const { trackingNumber = '' } = useParams<{ trackingNumber: string }>();
  const normalized = trackingNumber.toUpperCase();
  const { user } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const isCustomer = user?.role === 'CUSTOMER';
  const fallback = FALLBACK_BACK[user?.role ?? ''] ?? { to: '/dashboard', label: 'Back to dashboard' };
  // Staff and merchants arrive from a list: go back to exactly where they were.
  const canGoBack = !isCustomer && location.key !== 'default';
  const [copied, setCopied] = useState(false);

  const [shareError, setShareError] = useState<string | null>(null);

  const copyFallback = (text: string): boolean => {
    const el = document.createElement('textarea');
    el.value = text;
    el.setAttribute('readonly', '');
    el.style.position = 'fixed';
    el.style.opacity = '0';
    document.body.appendChild(el);
    el.select();
    try {
      return document.execCommand('copy');
    } catch {
      return false;
    } finally {
      document.body.removeChild(el);
    }
  };

  const shareLink = async () => {
    const url = `${window.location.origin}/track/${normalized}`;
    setShareError(null);
    let ok = false;
    try {
      await navigator.clipboard.writeText(url);
      ok = true;
    } catch {
      ok = copyFallback(url); // Clipboard API needs HTTPS; fall back to execCommand
    }
    if (ok) {
      setCopied(true);
      window.setTimeout(() => setCopied(false), 2000);
    } else {
      setShareError(`Couldn't copy automatically. Copy this link: ${url}`);
    }
  };

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <PageHeader
          eyebrow="Parcel tracking"
          title={`Parcel ${normalized}`} subtitle={isCustomer ? 'Live status of your delivery' : 'Live status of this delivery'} />
        <div className="flex gap-2">
          <button
            type="button"
            onClick={shareLink}
            className="rounded-xl border border-ink/10 bg-white px-4 py-3 text-sm font-semibold text-ink transition hover:bg-mist"
          >
            {copied ? 'Link copied' : 'Share tracking link'}
          </button>
          <Link
            to={`/track/${normalized}`}
            className="rounded-xl bg-coral px-4 py-3 text-sm font-semibold text-white shadow-lg shadow-coral/20 transition hover:bg-coral/90"
          >
            Open public page
          </Link>
        </div>
      </div>
      {shareError && (
        <p role="alert" className="select-all break-all rounded-xl bg-red-50 px-4 py-2 text-sm text-red-700">
          {shareError}
        </p>
      )}
      {canGoBack ? (
        <button
          type="button"
          onClick={() => navigate(-1)}
          className="inline-block text-sm font-medium text-ink/70 hover:text-ink hover:underline"
        >
          ← Back
        </button>
      ) : (
        <Link to={fallback.to} className="inline-block text-sm font-medium text-ink/70 hover:text-ink hover:underline">
          ← {fallback.label}
        </Link>
      )}
      <LiveParcelView trackingNumber={normalized} ownerView={isCustomer} />
    </div>
  );
}
