import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  ArrowRight,
  BellRing,
  Bike,
  Building2,
  Code2,
  MapPin,
  PackageCheck,
  PackageSearch,
  Route,
  ShieldCheck,
  Store,
  Truck,
  Zap,
} from "lucide-react";
import { SiteHeader } from "./components/SiteHeader";
import { SiteFooter } from "./components/SiteFooter";
import { HeroActionCard } from "./components/HeroActionCard";
import { getPublicCourierZones } from "../courier/api";
import type { ZoneOption } from "../courier/types";

const SHORTCUTS = [
  { icon: PackageSearch, label: "Track a parcel", hint: "Live map and status", to: "/track" },
  { icon: Truck, label: "Book a delivery", hint: "Door to door pickup", to: "/parcels/start" },
  { icon: Store, label: "Ship as a business", hint: "Merchant accounts", to: "/merchant/register" },
  { icon: Bike, label: "Drive with us", hint: "Join the courier fleet", to: "/courier/register" },
];

const SERVICES = [
  {
    icon: Zap,
    title: "SwiftDrop Express",
    body: "Same-day pickup inside a zone, with a courier assigned the moment the booking lands.",
  },
  {
    icon: Route,
    title: "Island-wide Standard",
    body: "Inter-zone delivery across all 25 districts, priced transparently by distance, size and weight.",
  },
  {
    icon: Building2,
    title: "Merchant Fulfilment",
    body: "Bulk order intake, API keys and webhooks so your store hands off shipments automatically.",
  },
  {
    icon: ShieldCheck,
    title: "Proof of Delivery",
    body: "Every handoff is captured with a signature or photo and written to an auditable status trail.",
  },
];

const STEPS = [
  {
    icon: PackageCheck,
    title: "Book in under a minute",
    body: "Pick up and drop off from your saved addresses or straight off the map. The rate is quoted before you confirm.",
  },
  {
    icon: Route,
    title: "We dispatch the nearest courier",
    body: "Dispatchers see every unassigned parcel in one queue and route it to the courier already working that zone.",
  },
  {
    icon: BellRing,
    title: "Everyone stays in the loop",
    body: "Live tracking on a map, plus a notification at every status change — for you and for your recipient.",
  },
];

const STATS = [
  { value: "25", label: "Districts covered" },
  { value: "<60s", label: "Average booking time" },
  { value: "100%", label: "Deliveries with proof" },
  { value: "24/7", label: "Parcel tracking" },
];

export function HomePage() {
  return (
    <div className="min-h-screen bg-white text-ink">
      <SiteHeader />
      <main>
        <Hero />
        <Shortcuts />
        <Services />
        <Coverage />
        <HowItWorks />
        <ForBusiness />
        <FinalCta />
      </main>
      <SiteFooter />
    </div>
  );
}

function Hero() {
  return (
    <section id="track" className="relative overflow-hidden bg-ink text-white">
      {/* The brand ring motif carried over from the sign-in screen. */}
      <div className="pointer-events-none absolute -right-40 top-10 h-[30rem] w-[30rem] rounded-full border-[60px] border-coral/80" />
      <div className="pointer-events-none absolute -left-24 -bottom-32 h-80 w-80 rounded-full bg-mint/5" />

      <div className="relative mx-auto grid max-w-7xl items-center gap-12 px-6 py-16 lg:grid-cols-[1.05fr_0.95fr] lg:py-24">
        <div>
          <p className="mb-6 flex items-center gap-2 text-sm font-bold uppercase tracking-[0.18em] text-mint">
            <Zap size={16} />
            Delivery, in motion
          </p>
          <h1 className="font-display text-5xl leading-[0.95] sm:text-6xl lg:text-7xl">
            Move the world
            <br />
            <span className="text-mint">a little faster.</span>
          </h1>
          <p className="mt-6 max-w-lg text-lg leading-relaxed text-white/60">
            Book a courier, watch it move on the map, and know the moment it lands. SwiftDrop runs
            parcels across every district of Sri Lanka from one calm command center.
          </p>
          <div className="mt-8 flex flex-wrap gap-3">
            <Link
              to="/parcels/start"
              className="flex items-center gap-2 rounded-xl bg-coral px-6 py-3.5 font-semibold text-white transition hover:bg-coral/90"
            >
              Send a parcel
              <ArrowRight size={18} />
            </Link>
            <Link
              to="/merchant/register"
              className="rounded-xl border border-white/20 px-6 py-3.5 font-semibold text-white transition hover:bg-white/10"
            >
              Open a business account
            </Link>
          </div>
        </div>

        <div className="lg:pl-4">
          <HeroActionCard />
        </div>
      </div>

      <div className="relative border-t border-white/10">
        <div className="mx-auto grid max-w-7xl grid-cols-2 gap-px px-6 lg:grid-cols-4">
          {STATS.map((stat) => (
            <div key={stat.label} className="py-7 lg:py-8">
              <p className="font-display text-4xl font-bold text-mint">{stat.value}</p>
              <p className="mt-1 text-sm text-white/50">{stat.label}</p>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}

function Shortcuts() {
  return (
    <section className="bg-mist py-12">
      <div className="mx-auto grid max-w-7xl gap-4 px-6 sm:grid-cols-2 lg:grid-cols-4">
        {SHORTCUTS.map(({ icon: Icon, label, hint, to }) => (
          <Link
            key={label}
            to={to}
            className="group flex items-center gap-4 rounded-2xl border border-ink/10 bg-white p-5 transition hover:-translate-y-0.5 hover:border-ink/20 hover:shadow-lg hover:shadow-ink/5"
          >
            <span className="grid h-12 w-12 shrink-0 place-items-center rounded-xl bg-mint text-ink">
              <Icon size={20} />
            </span>
            <span className="min-w-0">
              <span className="block font-semibold">{label}</span>
              <span className="block text-sm text-ink/55">{hint}</span>
            </span>
            <ArrowRight
              size={18}
              className="ml-auto shrink-0 text-ink/25 transition group-hover:translate-x-0.5 group-hover:text-coral"
            />
          </Link>
        ))}
      </div>
    </section>
  );
}

function SectionHeading({
  eyebrow,
  title,
  body,
}: {
  eyebrow: string;
  title: string;
  body?: string;
}) {
  return (
    <div className="max-w-2xl">
      <p className="text-xs font-bold uppercase tracking-[0.18em] text-coral">{eyebrow}</p>
      <h2 className="mt-3 font-display text-4xl font-bold leading-tight sm:text-5xl">{title}</h2>
      {body && <p className="mt-4 text-lg leading-relaxed text-ink/60">{body}</p>}
    </div>
  );
}

function Services() {
  return (
    <section className="py-20">
      <div className="mx-auto max-w-7xl px-6">
        <SectionHeading
          eyebrow="Our services"
          title="Every kind of parcel, one network."
          body="From a single document across Colombo to a merchant shipping hundreds of orders a week, the same dispatch engine moves it."
        />
        <div className="mt-12 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          {SERVICES.map(({ icon: Icon, title, body }) => (
            <article
              key={title}
              className="flex flex-col rounded-2xl border border-ink/10 bg-white p-6 transition hover:border-ink/20 hover:shadow-lg hover:shadow-ink/5"
            >
              <span className="mb-5 grid h-11 w-11 place-items-center rounded-xl bg-ink text-mint">
                <Icon size={20} />
              </span>
              <h3 className="font-display text-xl font-bold">{title}</h3>
              <p className="mt-2 text-sm leading-relaxed text-ink/60">{body}</p>
            </article>
          ))}
        </div>
      </div>
    </section>
  );
}

function Coverage() {
  const [zones, setZones] = useState<ZoneOption[]>([]);

  useEffect(() => {
    let active = true;
    getPublicCourierZones()
      .then((data) => {
        if (active) setZones(data);
      })
      .catch(() => {
        /* Coverage is decorative here: the page still reads fine without it. */
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <section id="coverage" className="bg-mist py-20">
      <div className="mx-auto grid max-w-7xl gap-12 px-6 lg:grid-cols-[0.9fr_1.1fr]">
        <SectionHeading
          eyebrow="Coverage"
          title="We deliver where you are."
          body="Every district belongs to a dispatch zone, and every zone has couriers on the road. Rates are quoted from those zones, so the price you see is the price you pay."
        />
        <div>
          {zones.length > 0 ? (
            <ul className="flex flex-wrap gap-2">
              {zones.map((zone) => (
                <li
                  key={zone.id}
                  className="flex items-center gap-1.5 rounded-xl border border-ink/10 bg-white px-3.5 py-2 text-sm font-medium"
                >
                  <MapPin size={13} className="text-coral" />
                  {zone.district}
                </li>
              ))}
            </ul>
          ) : (
            <p className="text-sm text-ink/50">Loading delivery zones…</p>
          )}
          <Link
            to="/calculator"
            className="mt-7 inline-flex items-center gap-2 font-semibold text-coral hover:underline"
          >
            Check a rate between two districts
            <ArrowRight size={16} />
          </Link>
        </div>
      </div>
    </section>
  );
}

function HowItWorks() {
  return (
    <section className="py-20">
      <div className="mx-auto max-w-7xl px-6">
        <SectionHeading eyebrow="How it works" title="Three steps, start to doorstep." />
        <ol className="mt-12 grid gap-8 lg:grid-cols-3">
          {STEPS.map(({ icon: Icon, title, body }, index) => (
            <li key={title} className="border-t-2 border-ink/10 pt-6">
              <div className="flex items-center gap-3">
                <span className="grid h-10 w-10 place-items-center rounded-xl bg-coral/10 text-coral">
                  <Icon size={19} />
                </span>
                <span className="font-display text-sm font-bold uppercase tracking-wider text-ink/35">
                  Step {index + 1}
                </span>
              </div>
              <h3 className="mt-4 font-display text-2xl font-bold">{title}</h3>
              <p className="mt-2 leading-relaxed text-ink/60">{body}</p>
            </li>
          ))}
        </ol>
      </div>
    </section>
  );
}

function ForBusiness() {
  return (
    <section className="bg-ink py-20 text-white">
      <div className="mx-auto grid max-w-7xl items-center gap-12 px-6 lg:grid-cols-2">
        <div>
          <p className="text-xs font-bold uppercase tracking-[0.18em] text-mint">For business</p>
          <h2 className="mt-3 font-display text-4xl font-bold leading-tight sm:text-5xl">
            Plug SwiftDrop into your store.
          </h2>
          <p className="mt-4 text-lg leading-relaxed text-white/60">
            Create orders from your own checkout with a merchant API key, then let webhooks push every
            status change back to your system. No one has to re-key a shipment.
          </p>
          <div className="mt-8 flex flex-wrap gap-3">
            <Link
              to="/merchant/register"
              className="flex items-center gap-2 rounded-xl bg-coral px-6 py-3.5 font-semibold transition hover:bg-coral/90"
            >
              Register as a merchant
              <ArrowRight size={18} />
            </Link>
            <Link
              to="/login"
              className="rounded-xl border border-white/20 px-6 py-3.5 font-semibold transition hover:bg-white/10"
            >
              Sign in to your account
            </Link>
          </div>
        </div>

        <div className="rounded-2xl border border-white/10 bg-white/5 p-6">
          <div className="mb-4 flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-mint">
            <Code2 size={14} />
            Create an order
          </div>
          <pre className="overflow-x-auto rounded-xl bg-[#0c1b20] p-5 text-xs leading-relaxed text-white/75">
            <code>{`POST /api/v1/merchant/orders
X-API-Key: sk_live_••••••••

{
  "recipientName": "Nimal Perera",
  "pickupDistrict": "Colombo",
  "dropoffDistrict": "Kandy",
  "size": "M",
  "weightKg": 1.5
}

201 Created
{ "trackingNumber": "SD7K2M9QX4LP" }`}</code>
          </pre>
        </div>
      </div>
    </section>
  );
}

function FinalCta() {
  return (
    <section className="py-20">
      <div className="mx-auto max-w-7xl px-6">
        <div className="relative overflow-hidden rounded-3xl bg-mint px-8 py-14 text-center sm:px-14">
          <div className="pointer-events-none absolute -right-20 -top-24 h-64 w-64 rounded-full border-[40px] border-white/40" />
          <div className="relative">
            <h2 className="mx-auto max-w-2xl font-display text-4xl font-bold leading-tight sm:text-5xl">
              Your first parcel is a minute away.
            </h2>
            <p className="mx-auto mt-4 max-w-xl text-lg text-ink/65">
              Create a free account and book a pickup today — or track a parcel that is already on
              its way.
            </p>
            <div className="mt-8 flex flex-wrap justify-center gap-3">
              <Link
                to="/signup"
                className="flex items-center gap-2 rounded-xl bg-ink px-7 py-3.5 font-semibold text-white transition hover:bg-ink/90"
              >
                Create an account
                <ArrowRight size={18} />
              </Link>
              <Link
                to="/track"
                className="rounded-xl border border-ink/20 px-7 py-3.5 font-semibold transition hover:bg-white/60"
              >
                Track a parcel
              </Link>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
