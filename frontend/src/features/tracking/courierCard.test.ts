import { describe, expect, it } from 'vitest';
import { courierCardMode, initialOf, telHref, vehicleSummary } from './courierCard';
import type { CourierPublicInfo, ParcelStatus } from './types';

const active: CourierPublicInfo = {
  displayName: 'Kasun P.',
  photoUrl: null,
  vehicleType: 'MOTORBIKE',
  vehicleModel: 'Honda CB125',
  vehicleColor: 'Red',
  plateMasked: 'BCD-48••',
  active: true,
};
const finished: CourierPublicInfo = { ...active, photoUrl: null, vehicleModel: null, vehicleColor: null, plateMasked: null, vehicleType: null, active: false };

describe('courierCardMode', () => {
  it('says "not assigned yet" while no courier is assigned', () => {
    expect(courierCardMode('CREATED', null)).toBe('unassigned');
    expect(courierCardMode('CREATED', undefined)).toBe('unassigned');
  });

  it('shows the full card for a courier assigned while the parcel is still CREATED', () => {
    expect(courierCardMode('CREATED', active)).toBe('active');
  });

  it.each(['PICKED_UP', 'IN_TRANSIT', 'OUT_FOR_DELIVERY'] as ParcelStatus[])('shows the full card at %s', (status) => {
    expect(courierCardMode(status, active)).toBe('active');
  });

  it.each(['DELIVERED', 'FAILED'] as ParcelStatus[])('shows one line at %s', (status) => {
    expect(courierCardMode(status, finished)).toBe('finished');
  });

  it('shows nothing for a finished parcel without a courier record', () => {
    expect(courierCardMode('DELIVERED', null)).toBe('hidden');
  });

  it('shows nothing for a cancelled parcel, even with a courier', () => {
    expect(courierCardMode('CANCELLED', active)).toBe('hidden');
    expect(courierCardMode('CANCELLED', null)).toBe('hidden');
  });
});

describe('helpers', () => {
  it('builds the vehicle line from colour, model and type', () => {
    expect(vehicleSummary(active)).toBe('Red Honda CB125');
    expect(vehicleSummary({ vehicleType: 'MOTORBIKE', vehicleModel: null, vehicleColor: null })).toBe('Motorbike');
    expect(vehicleSummary({ vehicleType: 'THREE_WHEELER', vehicleModel: null, vehicleColor: 'Yellow' })).toBe('Yellow Three-wheeler');
    expect(vehicleSummary({ vehicleType: null, vehicleModel: null, vehicleColor: null })).toBe('');
  });

  it('keeps only digits and + in a tel: link', () => {
    expect(telHref('071 100-0003')).toBe('tel:0711000003');
    expect(telHref('+94 71 100 0003')).toBe('tel:+94711000003');
    expect(telHref('0711000003"><script>')).toBe('tel:0711000003');
  });

  it('takes the first letter for the default avatar', () => {
    expect(initialOf('Kasun P.')).toBe('K');
    expect(initialOf('  ')).toBe('?');
    expect(initialOf('')).toBe('?');
  });
});
