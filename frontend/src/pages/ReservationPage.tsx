import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { eventsApi, paymentsApi, reservationsApi } from '../api/client';
import type { PaymentResponse, ReservationResponse } from '../api/types';
import { ApiErrorMessage } from '../components/ApiErrorMessage';
import { formatMoney, remainingTime } from '../utils/format';

export function ReservationPage() {
  const { reservationId } = useParams();
  const [reservation, setReservation] = useState<ReservationResponse | null>(null);
  const [payment, setPayment] = useState<PaymentResponse | null>(null);
  const [currency, setCurrency] = useState('USD');
  const [now, setNow] = useState(Date.now());
  const [loading, setLoading] = useState(true);
  const [processing, setProcessing] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const loadReservation = useCallback(async () => {
    if (!reservationId) {
      return;
    }
    const nextReservation = await reservationsApi.get(reservationId);
    setReservation(nextReservation);
    setCurrency((await eventsApi.get(nextReservation.eventId)).currency);
  }, [reservationId]);

  useEffect(() => {
    void loadReservation()
      .catch(setError)
      .finally(() => setLoading(false));
  }, [loadReservation]);

  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, []);

  const pay = async () => {
    if (!reservationId) {
      return;
    }
    setProcessing(true);
    setError(null);
    try {
      setPayment(await paymentsApi.confirm(reservationId));
      await loadReservation();
    } catch (requestError) {
      setError(requestError);
    } finally {
      setProcessing(false);
    }
  };

  const cancel = async () => {
    if (!reservationId) {
      return;
    }
    setProcessing(true);
    setError(null);
    try {
      setReservation(await reservationsApi.cancel(reservationId));
    } catch (requestError) {
      setError(requestError);
    } finally {
      setProcessing(false);
    }
  };

  if (loading) {
    return <div className="page-state">Loading your reservation...</div>;
  }
  if (!reservation) {
    return <div className="page"><ApiErrorMessage error={error ?? new Error('Reservation not found.')} /></div>;
  }

  const active = reservation.status === 'ACTIVE';
  return (
    <div className="page reservation-page">
      <Link className="back-link" to={`/events/${reservation.eventId}`}>&lt;- Back to event</Link>
      <section className="reservation-hero">
        <div>
          <p className="eyebrow">Reservation {reservation.status.toLowerCase()}</p>
          <h1>{active ? 'Your seats are held.' : `Reservation ${reservation.status.toLowerCase()}.`}</h1>
          {active && <p>Complete payment before the hold expires. Seats return to the map when the timer reaches zero.</p>}
        </div>
        {active && <div className="hold-timer"><span>Time remaining</span><strong>{remainingTime(reservation.expiresAt, now)}</strong></div>}
      </section>

      <div className="reservation-layout">
        <section className="ticket-summary">
          <h2>Seats</h2>
          {reservation.seats.map((seat) => (
            <div className="line-item" key={seat.seatId}>
              <div><strong>{seat.label}</strong><span>{seat.categoryName}</span></div>
              <strong>{formatMoney(seat.priceMinor, currency)}</strong>
            </div>
          ))}
          <div className="order-total"><span>Total</span><strong>{formatMoney(reservation.totalMinor, currency)}</strong></div>
        </section>
        <aside className="payment-panel">
          {active && <>
            <h2>Confirm your booking</h2>
            <p>This development checkout uses the configured mock payment provider.</p>
            <button className="button button-wide" disabled={processing || Date.parse(reservation.expiresAt) <= now} type="button" onClick={() => void pay()}>
              {processing ? 'Confirming payment...' : `Pay ${formatMoney(reservation.totalMinor, currency)}`}
            </button>
            <button className="button button-danger button-wide" disabled={processing} type="button" onClick={() => void cancel()}>Release seats</button>
          </>}
          {reservation.status === 'CONFIRMED' && !payment && <p>Your booking is confirmed. Refresh this page after a payment response to view issued tickets.</p>}
          <ApiErrorMessage error={error} />
        </aside>
      </div>

      {payment && <section className="issued-tickets">
        <p className="eyebrow">Payment confirmed</p>
        <h2>Your tickets</h2>
        <div className="ticket-grid">
          {payment.tickets.map((ticket) => (
            <article className="ticket-card" key={ticket.id}>
              <span className="ticket-code">{ticket.code}</span>
              <strong>{ticket.seatLabel}</strong>
              <span>{ticket.status.replace('_', ' ')}</span>
            </article>
          ))}
        </div>
      </section>}
    </div>
  );
}
