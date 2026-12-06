import { Link } from "react-router-dom";
import { Mail, MapPin, Phone } from "lucide-react";
import { BrandMark } from "../../../components/BrandMark";

const COLUMNS: { title: string; links: { label: string; to: string }[] }[] = [
  {
    title: "Ship",
    links: [
      { label: "Book a delivery", to: "/parcels/start" },
      { label: "Get a rate", to: "/calculator" },
      { label: "Delivery zones", to: "/#coverage" },
      { label: "Create an account", to: "/signup" },
    ],
  },
  {
    title: "Track",
    links: [
      { label: "Track a parcel", to: "/track" },
      { label: "My parcels", to: "/parcels" },
      { label: "Delivery statuses", to: "/track" },
    ],
  },
  {
    title: "Business",
    links: [
      { label: "Become a merchant", to: "/merchant/register" },
      { label: "Merchant API keys", to: "/merchant/api-keys" },
      { label: "Webhooks", to: "/webhooks" },
      { label: "Drive with us", to: "/courier/register" },
    ],
  },
  {
    title: "Company",
    links: [
      { label: "Sign in", to: "/login" },
      { label: "Support", to: "/track" },
      { label: "Dashboard", to: "/dashboard" },
    ],
  },
];

export function SiteFooter() {
  return (
    <footer className="bg-ink text-white">
      <div className="mx-auto max-w-7xl px-6 py-14">
        <div className="grid gap-10 lg:grid-cols-[1.3fr_2.7fr]">
          <div>
            <Link to="/" className="flex items-center font-display text-2xl font-bold">
              <BrandMark />
              swift<span className="text-coral">drop</span>
            </Link>
            <p className="mt-4 max-w-xs text-sm leading-relaxed text-white/55">
              One calm command center for every parcel, every route, and every handoff — across all 25
              districts of Sri Lanka.
            </p>
            <ul className="mt-6 space-y-2 text-sm text-white/55">
              <li className="flex items-center gap-2">
                <Phone size={14} className="text-mint" />
                <a href="tel:+94112000000" className="hover:text-white">
                  +94 11 200 0000
                </a>
              </li>
              <li className="flex items-center gap-2">
                <Mail size={14} className="text-mint" />
                <a href="mailto:hello@swiftdropto.homes" className="hover:text-white">
                  hello@swiftdropto.homes
                </a>
              </li>
              <li className="flex items-center gap-2">
                <MapPin size={14} className="text-mint" />
                Colombo, Sri Lanka
              </li>
            </ul>
          </div>

          <div className="grid gap-8 sm:grid-cols-2 lg:grid-cols-4">
            {COLUMNS.map((column) => (
              <div key={column.title}>
                <h3 className="text-xs font-bold uppercase tracking-wider text-mint">{column.title}</h3>
                <ul className="mt-4 space-y-2.5">
                  {column.links.map((link) => (
                    <li key={link.label}>
                      <Link to={link.to} className="text-sm text-white/60 transition hover:text-white">
                        {link.label}
                      </Link>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        </div>

        <div className="mt-12 flex flex-col gap-3 border-t border-white/10 pt-6 text-xs text-white/40 sm:flex-row sm:items-center sm:justify-between">
          <p>SwiftDrop operations platform · 2026</p>
          <p>Built by Apex10 · Enterprise Application Development</p>
        </div>
      </div>
    </footer>
  );
}
