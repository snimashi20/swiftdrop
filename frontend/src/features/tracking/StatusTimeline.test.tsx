import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import StatusTimeline from './components/StatusTimeline';
import type { EtaResult } from './types';

const timeline = [
  { status: 'CREATED' as const, changedAt: '2026-12-04T10:00:00Z' },
  { status: 'PICKED_UP' as const, changedAt: '2026-12-04T11:00:00Z' },
];

const eta: EtaResult = {
  trackingNumber: 'SD7K2M9QX4LP',
  status: 'PICKED_UP',
  sameDistrict: true,
  windowFrom: null,
  windowTo: null,
  latestDeliveryBy: null,
  delayed: false,
  delayMinutes: 0,
  steps: [
    { status: 'CREATED', expectedAt: null, actualAt: '2026-12-04T10:00:00Z' },
    { status: 'PICKED_UP', expectedAt: null, actualAt: '2026-12-04T11:00:00Z' },
    { status: 'IN_TRANSIT', expectedAt: '2099-12-04T13:00:00Z', actualAt: null },
    { status: 'OUT_FOR_DELIVERY', expectedAt: '2099-12-04T15:00:00Z', actualAt: null },
    { status: 'DELIVERED', expectedAt: '2099-12-04T16:00:00Z', actualAt: null },
  ],
};

describe('StatusTimeline (vertical)', () => {
  it('lists every step in order with expected times for the steps ahead', () => {
    render(<StatusTimeline status="PICKED_UP" timeline={timeline} eta={eta} orientation="vertical" />);
    const items = screen.getAllByRole('listitem');
    expect(items).toHaveLength(5);
    expect(items[0].textContent).toContain('Created');
    expect(items[4].textContent).toContain('Delivered');
    expect(screen.getAllByText(/Expected by/)).toHaveLength(3);
  });

  it('still shows the times that already happened when there is no estimate', () => {
    render(<StatusTimeline status="PICKED_UP" timeline={timeline} orientation="vertical" />);
    expect(screen.queryByText(/Expected by/)).toBeNull();
    expect(screen.getAllByRole('listitem')[1].textContent).toContain('Picked up');
  });

  it('explains a cancelled delivery', () => {
    render(<StatusTimeline status="CANCELLED" timeline={timeline} orientation="vertical" />);
    expect(screen.getByText('This delivery was cancelled')).toBeTruthy();
  });
});
