import { render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import LiveParcelView from './components/LiveParcelView';
import type { TrackingResult } from './types';

const data: TrackingResult = {
  trackingNumber: 'SD7K2M9QX4LP',
  status: 'IN_TRANSIT',
  receiverName: 'N. Perera',
  pickupCity: 'Colombo',
  dropoffCity: 'Kandy',
  timeline: [
    { status: 'CREATED', changedAt: '2026-10-28T08:00:00Z' },
    { status: 'PICKED_UP', changedAt: '2026-10-28T10:00:00Z' },
    { status: 'IN_TRANSIT', changedAt: '2026-10-28T13:40:00Z' },
  ],
  courier: {
    displayName: 'Kasun P.',
    photoUrl: null,
    vehicleType: 'MOTORBIKE',
    vehicleModel: 'Honda CB125',
    vehicleColor: 'Red',
    plateMasked: 'BCD-48••',
    active: true,
  },
};

vi.mock('./useLiveTracking', () => ({
  useLiveTracking: () => ({ data, loading: false, error: null, live: true }),
}));
vi.mock('./useEta', () => ({ useEta: () => null }));
vi.mock('./useOwnerCourier', () => ({ useOwnerCourier: () => null }));
vi.mock('./components/TrackingMap', () => ({ default: () => <div>map</div> }));

function setScreen(wide: boolean) {
  window.matchMedia = ((query: string) => ({
    matches: wide,
    media: query,
    addEventListener: () => undefined,
    removeEventListener: () => undefined,
  })) as unknown as typeof window.matchMedia;
}

const original = window.matchMedia;
beforeEach(() => setScreen(true));
afterEach(() => {
  window.matchMedia = original;
});

describe('LiveParcelView layout', () => {
  it('puts the progress strip first and the courier card right after it on a wide screen', () => {
    render(<LiveParcelView trackingNumber="SD7K2M9QX4LP" />);
    const progress = screen.getByRole('region', { name: 'Shipment progress' });
    const courier = screen.getByRole('region', { name: 'Courier' });

    expect(progress.compareDocumentPosition(courier) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    // slim strip: no history list, and the steps are laid out in a row
    expect(within(progress).queryByText('History')).not.toBeInTheDocument();
    expect(within(progress).getAllByRole('listitem')).toHaveLength(5);
    expect(screen.queryByRole('heading', { name: 'Shipment progress' })).not.toBeInTheDocument();
  });

  it('shows the vertical progress list above the courier card on a phone', () => {
    setScreen(false);
    render(<LiveParcelView trackingNumber="SD7K2M9QX4LP" />);
    const progress = screen.getByRole('region', { name: 'Shipment progress' });
    const courier = screen.getByRole('region', { name: 'Courier' });

    expect(screen.getByRole('heading', { name: 'Shipment progress' })).toBeInTheDocument();
    expect(progress.compareDocumentPosition(courier) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(screen.getAllByRole('region', { name: 'Shipment progress' })).toHaveLength(1);
  });

  it('shows the courier card only once', () => {
    render(<LiveParcelView trackingNumber="SD7K2M9QX4LP" />);
    expect(screen.getAllByRole('region', { name: 'Courier' })).toHaveLength(1);
  });
});
