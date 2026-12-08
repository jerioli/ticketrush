import type { SeatDto, SeatMapResponse } from '../api/types';
import { formatMoney } from '../utils/format';

interface SeatMapProps {
  seatMap: SeatMapResponse;
  selectedSeatIds: Set<string>;
  currency: string;
  onToggle: (seat: SeatDto) => void;
}

export function SeatMap({ seatMap, selectedSeatIds, currency, onToggle }: SeatMapProps) {
  return (
    <section className="seat-map-panel">
      <div className="seat-map-summary">
        <div>
          <p className="eyebrow">Live availability</p>
          <h2>{seatMap.availableSeats} seats available</h2>
        </div>
        <div className="seat-legend" aria-label="Seat status legend">
          <span><i className="seat-key available" /> Available</span>
          <span><i className="seat-key selected" /> Selected</span>
          <span><i className="seat-key reserved" /> Held</span>
          <span><i className="seat-key sold" /> Sold</span>
        </div>
      </div>
      <div className="seat-sections">
        {seatMap.sections.map((section) => (
          <section className="seat-section" key={section.sectionId}>
            <div className="section-heading">
              <h3>{section.sectionName}</h3>
              <span>{section.seats.length} seats</span>
            </div>
            <div className="seat-grid">
              {section.seats.map((seat) => {
                const selected = selectedSeatIds.has(seat.id);
                return (
                  <button
                    aria-pressed={selected}
                    className={`seat ${seat.status.toLowerCase()} ${selected ? 'is-selected' : ''}`}
                    disabled={seat.status !== 'AVAILABLE'}
                    key={seat.id}
                    title={`${seat.label} / ${seat.categoryCode} / ${formatMoney(seat.priceMinor, currency)}`}
                    type="button"
                    onClick={() => onToggle(seat)}
                  >
                    <span>{seat.label}</span>
                    <small>{formatMoney(seat.priceMinor, currency)}</small>
                  </button>
                );
              })}
            </div>
          </section>
        ))}
      </div>
    </section>
  );
}
