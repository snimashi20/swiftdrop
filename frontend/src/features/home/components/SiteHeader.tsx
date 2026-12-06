import { useEffect, useState } from "react";
import { Link, NavLink } from "react-router-dom";
import { Menu, Phone, Search, X } from "lucide-react";
import { BrandMark } from "../../../components/BrandMark";
import { useAuth } from "../../auth/AuthContext";

const NAV = [
  { label: "Track", to: "/track" },
  { label: "Ship", to: "/parcels/start" },
  { label: "Rates", to: "/calculator" },
  { label: "Business", to: "/merchant/register" },
  { label: "Drive with us", to: "/courier/register" },
];

/**
 * Public marketing header for the landing page.
 *
 * Mirrors the two-tier structure carriers use (a thin utility strip over the
 * main nav) so the primary actions — track, ship, rates — stay one click away
 * at every breakpoint.
 */
export function SiteHeader() {
  const { user } = useAuth();
  const [open, setOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 8);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  return (
    <header className="sticky top-0 z-50">
      {/* Utility strip */}
      <div className="hidden bg-ink text-white/70 md:block">
        <div className="mx-auto flex h-9 max-w-7xl items-center justify-between px-6 text-xs">
          <p className="flex items-center gap-2">
            <span className="h-1.5 w-1.5 rounded-full bg-mint" />
            Island-wide delivery across all 25 districts of Sri Lanka
          </p>
          <div className="flex items-center gap-5">
            <a href="tel:+94112000000" className="flex items-center gap-1.5 hover:text-white">
              <Phone size={12} />
              +94 11 200 0000
            </a>
            <Link to="/track" className="hover:text-white">
              Customer support
            </Link>
          </div>
        </div>
      </div>

      {/* Main nav */}
      <div
        className={`border-b border-ink/10 bg-white/95 backdrop-blur transition-shadow ${
          scrolled ? "shadow-sm" : ""
        }`}
      >
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-6 px-6">
          <Link to="/" className="flex shrink-0 items-center font-display text-2xl font-bold tracking-tight">
            <BrandMark />
            swift<span className="text-coral">drop</span>
          </Link>

          <nav className="hidden items-center gap-1 lg:flex" aria-label="Main">
            {NAV.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                className="rounded-lg px-3 py-2 text-sm font-semibold text-ink/70 transition hover:bg-mist hover:text-ink"
              >
                {item.label}
              </NavLink>
            ))}
          </nav>

          <div className="flex items-center gap-2">
            <a
              href="#track"
              className="hidden h-10 w-10 place-items-center rounded-lg text-ink/60 transition hover:bg-mist hover:text-ink sm:grid"
              aria-label="Jump to parcel tracking"
            >
              <Search size={18} />
            </a>
            {user ? (
              <Link
                to="/dashboard"
                className="rounded-xl bg-ink px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-ink/90"
              >
                My dashboard
              </Link>
            ) : (
              <>
                <Link
                  to="/login"
                  className="hidden rounded-xl px-4 py-2.5 text-sm font-semibold text-ink/70 transition hover:bg-mist hover:text-ink sm:block"
                >
                  Sign in
                </Link>
                <Link
                  to="/signup"
                  className="rounded-xl bg-coral px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-coral/90"
                >
                  Get started
                </Link>
              </>
            )}
            <button
              type="button"
              onClick={() => setOpen((v) => !v)}
              className="grid h-10 w-10 place-items-center rounded-lg text-ink transition hover:bg-mist lg:hidden"
              aria-label={open ? "Close menu" : "Open menu"}
              aria-expanded={open}
            >
              {open ? <X size={20} /> : <Menu size={20} />}
            </button>
          </div>
        </div>

        {open && (
          <nav className="border-t border-ink/10 bg-white px-6 py-3 lg:hidden" aria-label="Mobile">
            {NAV.map((item) => (
              <Link
                key={item.to}
                to={item.to}
                onClick={() => setOpen(false)}
                className="block rounded-lg px-3 py-3 text-sm font-semibold text-ink/80 hover:bg-mist"
              >
                {item.label}
              </Link>
            ))}
            {!user && (
              <Link
                to="/login"
                onClick={() => setOpen(false)}
                className="block rounded-lg px-3 py-3 text-sm font-semibold text-ink/80 hover:bg-mist sm:hidden"
              >
                Sign in
              </Link>
            )}
          </nav>
        )}
      </div>
    </header>
  );
}
