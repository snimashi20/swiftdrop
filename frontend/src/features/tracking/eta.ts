/** Small formatting helpers for delivery estimates. */

const TIME: Intl.DateTimeFormatOptions = { hour: 'numeric', minute: '2-digit' };

export function formatClock(iso: string): string {
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleTimeString([], TIME);
}

function startOfDay(d: Date): number {
  return new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime();
}

/** "today", "tomorrow", or a short date such as "Dec 6". */
export function dayLabel(iso: string, now: Date = new Date()): string {
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const diffDays = Math.round((startOfDay(d) - startOfDay(now)) / 86_400_000);
  if (diffDays === 0) return 'today';
  if (diffDays === 1) return 'tomorrow';
  return d.toLocaleDateString([], { month: 'short', day: 'numeric' });
}

/** "2:00 PM" for today, otherwise "Dec 6, 2:00 PM". */
export function formatShort(iso: string, now: Date = new Date()): string {
  return dayLabel(iso, now) === 'today' ? formatClock(iso) : `${dayLabel(iso, now)}, ${formatClock(iso)}`;
}

/** 45 -> "45 min", 135 -> "2 h 15 min", 17356 -> "12 days 1 h". */
export function formatDelay(minutes: number): string {
  if (minutes < 60) return `${minutes} min`;
  if (minutes >= 1440) {
    const days = Math.floor(minutes / 1440);
    const hours = Math.floor((minutes % 1440) / 60);
    const dayText = `${days} ${days === 1 ? 'day' : 'days'}`;
    return hours === 0 ? dayText : `${dayText} ${hours} h`;
  }
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  return m === 0 ? `${h} h` : `${h} h ${m} min`;
}

/** "tomorrow, 10:15 PM" -> "Tomorrow, 10:15 PM". */
export function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/** Whole minutes from now until the given time (negative when it is already past). */
export function minutesUntil(iso: string, now: Date = new Date()): number {
  const t = new Date(iso).getTime();
  return Number.isNaN(t) ? 0 : Math.round((t - now.getTime()) / 60_000);
}
