import { Clock3, FileText, MapPin } from 'lucide-react';

const TIPS = [
  { icon: FileText, title: 'Find your number', text: 'It is on your receipt, in your booking e-mail and in the SMS we send.' },
  { icon: MapPin, title: 'Live map', text: 'See the pickup, the drop-off and where the parcel is right now.' },
  { icon: Clock3, title: 'Arrival estimate', text: 'Get an arrival window, a latest-by time and a warning if it runs late.' },
];

export default function TrackingTips() {
  return (
    <div className="grid gap-4 sm:grid-cols-3 lg:grid-cols-1">
      {TIPS.map(({ icon: Icon, title, text }) => (
        <div key={title} className="flex gap-4 rounded-2xl border border-ink/10 bg-white p-5 shadow-sm">
          <div className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-coral/10 text-coral">
            <Icon size={20} />
          </div>
          <div>
            <h3 className="font-display text-lg font-bold text-ink">{title}</h3>
            <p className="mt-1 text-sm text-ink/55">{text}</p>
          </div>
        </div>
      ))}
    </div>
  );
}
