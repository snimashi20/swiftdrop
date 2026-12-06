import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import TrackSearchForm from './components/TrackSearchForm';
import { shipmentPath } from './paths';

function setup() {
  render(
    <MemoryRouter initialEntries={['/shipments']}>
      <Routes>
        <Route path="/shipments" element={<TrackSearchForm buildPath={shipmentPath} />} />
        <Route path="/shipments/:trackingNumber" element={<p>opened</p>} />
      </Routes>
    </MemoryRouter>,
  );
}

describe('TrackSearchForm', () => {
  it('rejects a number with the wrong format and stays on the page', () => {
    setup();
    fireEvent.change(screen.getByLabelText('Tracking number'), { target: { value: 'abc' } });
    fireEvent.click(screen.getByRole('button', { name: 'Track' }));
    expect(screen.getByRole('alert').textContent).toContain('SD7K2M9QX4LP');
    expect(screen.queryByText('opened')).toBeNull();
  });

  it('accepts a valid number in any letter case and opens the tracking page', () => {
    setup();
    fireEvent.change(screen.getByLabelText('Tracking number'), { target: { value: ' sd7k2m9qx4lp ' } });
    fireEvent.click(screen.getByRole('button', { name: 'Track' }));
    expect(screen.getByText('opened')).toBeTruthy();
  });
});
