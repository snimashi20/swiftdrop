import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import DeliveryEstimate from './components/DeliveryEstimate';
import { formatDelay } from './eta';
import type { EtaResult } from './types';

const base: EtaResult = {
  trackingNumber: 'SD7K2M9QX4LP',
  status: 'IN_TRANSIT',
  sameDistrict: true,
  windowFrom: new Date(Date.now() + 60 * 60_000).toISOString(),
  windowTo: new Date(Date.now() + 120 * 60_000).toISOString(),
  latestDeliveryBy: new Date(Date.now() + 240 * 60_000).toISOString(),
  delayed: false,
  delayMinutes: 0,
  steps: [],
};

describe('formatDelay', () => {
  it('formats minutes and hours', () => {
    expect(formatDelay(45)).toBe('45 min');
    expect(formatDelay(120)).toBe('2 h');
    expect(formatDelay(135)).toBe('2 h 15 min');
    expect(formatDelay(1440)).toBe('1 day');
    expect(formatDelay(17356)).toBe('12 days 1 h');
  });
});

describe('DeliveryEstimate', () => {
  it('shows the arrival window and the latest-by time', () => {
    render(<DeliveryEstimate eta={base} />);
    expect(screen.getByText('Estimated arrival')).toBeTruthy();
    expect(screen.getByText('Latest delivery by')).toBeTruthy();
    expect(screen.queryByText('Running late')).toBeNull();
  });

  it('shows the late banner when delayed', () => {
    render(<DeliveryEstimate eta={{ ...base, delayed: true, delayMinutes: 45 }} />);
    expect(screen.getByText('Running late')).toBeTruthy();
  });

  it('shows nothing once failed or cancelled', () => {
    const { container } = render(
      <DeliveryEstimate eta={{ ...base, status: 'CANCELLED', windowFrom: null, windowTo: null, latestDeliveryBy: null }} />,
    );
    expect(container.firstChild).toBeNull();
  });
});
