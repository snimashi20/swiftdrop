import PageHeader from './components/PageHeader';
import TrackSearchForm from './components/TrackSearchForm';
import TrackingTips from './components/TrackingTips';

/** Public page /track (no login, no sidebar). */
export default function TrackLookupPage() {
  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Parcel tracking"
        title="Track your parcel"
        subtitle="Enter your tracking number to see where your parcel is"
      />
      <div className="grid gap-6 lg:grid-cols-[1.4fr_1fr] lg:items-start">
        <section className="rounded-2xl border border-ink/10 bg-white p-6 shadow-sm sm:p-8">
          <h2 className="font-display text-2xl font-bold text-ink">Where is your parcel?</h2>
          <p className="mb-6 mt-1 text-sm text-ink/55">No account needed. You’ll find the number on your receipt.</p>
          <TrackSearchForm buildPath={(trackingNumber) => `/track/${trackingNumber}`} />
        </section>
        <TrackingTips />
      </div>
    </div>
  );
}
