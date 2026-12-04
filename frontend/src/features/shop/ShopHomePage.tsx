import { Link } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";

// Public home page (M8 shop). Replace the placeholder body with the real shop content.
export function ShopHomePage() {
  const { user } = useAuth();

  return (
    <div className="min-h-screen">
      <header className="flex items-center justify-between px-6 py-4">
        <Link to="/" className="font-display text-2xl font-bold text-ink">
          SwiftDrop
        </Link>
        <nav className="flex items-center gap-4">
          <Link to="/track" className="hover:text-coral transition">Track a parcel</Link>
          {user ? (
            <Link to="/app" className="font-bold text-coral hover:underline">My account</Link>
          ) : (
            <Link to="/login" className="font-bold text-coral hover:underline">Sign in</Link>
          )}
        </nav>
      </header>
      <main className="px-6 py-16 text-center">
        <h1 className="font-display text-4xl font-bold text-ink">Welcome to SwiftDrop</h1>
        <p className="mt-3 text-ink/70">Shop content goes here.</p>
      </main>
    </div>
  );
}
