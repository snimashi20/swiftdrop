import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import CourierCard from './components/CourierCard';
import type { CourierPublicInfo, OwnerCourier } from './types';

const publicInfo: CourierPublicInfo = {
  displayName: 'Kasun P.',
  photoUrl: null,
  vehicleType: 'MOTORBIKE',
  vehicleModel: 'Honda CB125',
  vehicleColor: 'Red',
  plateMasked: 'BCD-48••',
  active: true,
};

const owner: OwnerCourier = {
  displayName: 'Kasun P.',
  photoUrl: null,
  vehicleType: 'MOTORBIKE',
  vehicleModel: 'Honda CB125',
  vehicleColor: 'Red',
  plateNumber: 'BCD-4821',
  phone: '0711 000 003',
  canCall: true,
};

describe('CourierCard', () => {
  it('says the courier is not assigned yet when there is no courier', () => {
    render(<CourierCard status="CREATED" courier={null} />);
    expect(screen.getByText('Courier isn’t assigned yet')).toBeInTheDocument();
    expect(screen.getByText(/once one is assigned/i)).toBeInTheDocument();
    expect(screen.queryByRole('link')).not.toBeInTheDocument();
  });

  it('draws the not-assigned message as a plain white card like the other cards', () => {
    render(<CourierCard status="CREATED" courier={null} />);
    const card = screen.getByRole('region', { name: 'Courier' });
    expect(card).toHaveClass('bg-white');
    expect(card).not.toHaveClass('bg-mist/60');
    expect(card).not.toHaveClass('border-dashed');
  });

  it('shows name, vehicle and the masked plate on the public page, with no Call button', () => {
    render(<CourierCard status="IN_TRANSIT" courier={publicInfo} />);
    expect(screen.getByText('Kasun P.')).toBeInTheDocument();
    expect(screen.getByText('Red Honda CB125')).toBeInTheDocument();
    expect(screen.getByText('BCD-48••')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /call/i })).not.toBeInTheDocument();
    expect(screen.queryByText(/0711/)).not.toBeInTheDocument();
  });

  it('uses the courier initial as the default avatar when there is no photo', () => {
    render(<CourierCard status="PICKED_UP" courier={publicInfo} />);
    expect(screen.getByText('K')).toBeInTheDocument();
  });

  it('shows the photo when there is one', () => {
    render(<CourierCard status="PICKED_UP" courier={{ ...publicInfo, photoUrl: '/api/v1/tracking/courier-photos/a.jpg' }} />);
    expect(screen.getByAltText('Photo of Kasun P.')).toHaveAttribute('src', '/api/v1/tracking/courier-photos/a.jpg');
  });

  it('says the courier is on the way to pick up while the parcel is still CREATED', () => {
    render(<CourierCard status="CREATED" courier={publicInfo} />);
    expect(screen.getByText(/on the way to pick up your parcel/i)).toBeInTheDocument();
  });

  it('gives the owner the full plate and a Call link', () => {
    render(<CourierCard status="PICKED_UP" courier={publicInfo} owner={owner} />);
    expect(screen.getByText('BCD-4821')).toBeInTheDocument();
    expect(screen.queryByText('BCD-48••')).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: /call kasun p\./i })).toHaveAttribute('href', 'tel:0711000003');
  });

  it('shows no Call button when the owner response says the courier cannot be called', () => {
    render(<CourierCard status="PICKED_UP" courier={publicInfo} owner={{ ...owner, phone: null, canCall: false }} />);
    expect(screen.queryByRole('link', { name: /call/i })).not.toBeInTheDocument();
  });

  it('shows one line without a call button once the parcel is delivered', () => {
    const finished: CourierPublicInfo = { ...publicInfo, vehicleModel: null, vehicleColor: null, plateMasked: null, vehicleType: null, active: false };
    render(<CourierCard status="DELIVERED" courier={finished} owner={null} />);
    expect(screen.getByText(/Delivered by/)).toBeInTheDocument();
    expect(screen.getByText('Kasun P.')).toBeInTheDocument();
    expect(screen.queryByRole('link')).not.toBeInTheDocument();
  });

  it('says delivery was attempted when the parcel failed', () => {
    render(<CourierCard status="FAILED" courier={{ ...publicInfo, active: false }} />);
    expect(screen.getByText(/Delivery attempted by/)).toBeInTheDocument();
  });

  it('shows nothing for a cancelled parcel', () => {
    const { container } = render(<CourierCard status="CANCELLED" courier={publicInfo} />);
    expect(container).toBeEmptyDOMElement();
  });
});
