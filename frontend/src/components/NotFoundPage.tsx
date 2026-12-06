import { Link } from "react-router-dom";

export function NotFoundPage() {
  return (
    <main className="min-h-screen flex flex-col items-center justify-center gap-4 p-6 text-center">
      <h1 className="font-display text-4xl font-bold text-ink">Page not found</h1>
      <p className="text-ink/70">The page you are looking for does not exist.</p>
      <Link to="/" className="font-bold text-coral hover:underline">
        Back to home
      </Link>
    </main>
  );
}
