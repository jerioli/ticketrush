import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ApiError, eventsApi, reservationsApi } from '../api/client';
import type { EventResponse, SeatDto, SeatMapResponse, TicketCategoryResponse, WaitingRoomResponse } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { ApiErrorMessage } from '../components/ApiErrorMessage';
import { SeatMap } from '../components/SeatMap';
import { WaitingRoomPanel } from '../components/WaitingRoomPanel';
import { useSeatUpdates } from '../hooks/useSeatUpdates';
import { formatDate, formatMoney } from '../utils/format';

export function EventDetailPage() {
  const { eventId } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();
  const [event, setEvent] = useState<EventResponse | null>(null);
  const [categories, setCategories] = useState<TicketCategoryResponse[]>([]);
  const [seatMap, setSeatMap] = useState<SeatMapResponse | null>(null);
  const [selectedSeatIds, setSelectedSeatIds] = useState<Set<string>>(new Set());
  const [waitingRoom, setWaitingRoom] = useState<WaitingRoomResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [actionError, setActionError] = useState<unknown>(null);
  const [reserving, setReserving] = useState(false);

  const loadSeatMap = useCallback(async () => {
    if (!eventId) {
      return;
    }
    const nextSeatMap = await eventsApi.seatMap(eventId);
    const availableSeatIds = new Set(
      nextSeatMap.sections.flatMap((section) => section.seats)
        .filter((seat) => seat.status === 'AVAILABLE')
        .map((seat) => seat.id)
    );
    setSeatMap(nextSeatMap);
    setSelectedSeatIds((selected) => new Set([...selected].filter((seatId) => availableSeatIds.has(seatId))));
  }, [eventId]);

  useEffect(() => {
    if (!eventId) {
      return;
    }
    let active = true;
    setLoading(true);
    setError(null);
    void Promise.all([eventsApi.get(eventId), eventsApi.categories(eventId), eventsApi.seatMap(eventId)])
      .then(([nextEvent, nextCategories, nextSeatMap]) => {
        if (!active) {
          return;
        }
        setEvent(nextEvent);
        setCategories(nextCategories);
        setSeatMap(nextSeatMap);
      })
      .catch((requestError) => active && setError(requestError))
      .finally(() => active && setLoading(false));
    return () => {
      active = false;
    };
  }, [eventId]);

  const handleSeatUpdate = useCallback(() => {
    void loadSeatMap().catch(setActionError);
  }, [loadSeatMap]);

  useSeatUpdates(eventId, handleSeatUpdate);

  const toggleSeat = (seat: SeatDto) => {
    setSelectedSeatIds((selected) => {
      const next = new Set(selected);
      if (next.has(seat.id)) {
        next.delete(seat.id);
      } else {
        next.add(seat.id);
      }
      return next;
    });
  };

  const selectedSeats = seatMap?.sections.flatMap((section) => section.seats)
    .filter((seat) => selectedSeatIds.has(seat.id)) ?? [];
  const totalMinor = selectedSeats.reduce((total, seat) => total + seat.priceMinor, 0);

  const reserve = async () => {
    if (!event || !eventId) {
      return;
    }
    if (!user) {
      navigate('/login');
      return;
    }
    if (selectedSeats.length === 0) {
      setActionError(new Error('Select at least one available seat.'));
      return;
    }
    if (event.waitingRoomEnabled && waitingRoom?.status !== 'ADMITTED') {
      setActionError(new ApiError(403, 'WAITING_ROOM_REQUIRED', 'Join the waiting room and wait for admission before reserving.'));
      return;
    }

    setReserving(true);
    setActionError(null);
    try {
      const reservation = await reservationsApi.create(
        { eventId, seatIds: selectedSeats.map((seat) => seat.id) },
        waitingRoom?.token
      );
      localStorage.setItem('ticketrush_last_reservation', reservation.id);
      navigate(`/reservations/${reservation.id}`);
    } catch (requestError) {
      setActionError(requestError);
      void loadSeatMap().catch(() => undefined);
    } finally {
      setReserving(false);
    }
  };

  if (loading) {
    return <div className="page-state">Loading event and seat availability...</div>;
  }
  if (error || !event || !seatMap) {
    return <div className="page"><ApiErrorMessage error={error ?? new Error('Event not found.')} /></div>;
  }

  return (
    <div className="page event-detail-page">
      <Link className="back-link" to="/">&lt;- All events</Link>
      <section className="event-header">
        <div>
          <p className="eyebrow">{event.venueName ?? 'Live event'}</p>
          <h1>{event.title}</h1>
          <p className="event-description">{event.description ?? 'Choose your seats while availability lasts.'}</p>
          <div className="event-meta">
            <span>{formatDate(event.startsAt)}</span>
            <span>{event.maxPerCustomer} ticket maximum</span>
            <span className={`status-pill ${event.status.toLowerCase()}`}>{event.status.replace('_', ' ')}</span>
          </div>
        </div>
        <div className="sale-window">
          <span>Sales close</span>
          <strong>{formatDate(event.saleEndAt)}</strong>
        </div>
      </section>

      <WaitingRoomPanel
        enabled={event.waitingRoomEnabled}
        eventId={event.id}
        value={waitingRoom}
        onChange={setWaitingRoom}
      />

      <section className="category-strip" aria-label="Ticket categories">
        {categories.map((category) => (
          <div key={category.id}>
            <span>{category.name}</span>
            <strong>{formatMoney(category.priceMinor, category.currency)}</strong>
          </div>
        ))}
      </section>

      <div className="booking-layout">
        <SeatMap
          currency={event.currency}
          seatMap={seatMap}
          selectedSeatIds={selectedSeatIds}
          onToggle={toggleSeat}
        />
        <aside className="order-panel">
          <p className="eyebrow">Your selection</p>
          <h2>{selectedSeats.length === 0 ? 'Pick your seats' : `${selectedSeats.length} seat${selectedSeats.length === 1 ? '' : 's'} selected`}</h2>
          <div className="selected-seats">
            {selectedSeats.map((seat) => <span key={seat.id}>{seat.sectionName} / {seat.label}</span>)}
            {selectedSeats.length === 0 && <p className="muted">Available seats are shown in teal.</p>}
          </div>
          <div className="order-total"><span>Total</span><strong>{formatMoney(totalMinor, event.currency)}</strong></div>
          {!user && <p className="muted">Log in to reserve your seats.</p>}
          <button className="button button-wide" disabled={reserving || selectedSeats.length === 0 || event.status !== 'ON_SALE'} type="button" onClick={() => void reserve()}>
            {reserving ? 'Holding seats...' : 'Reserve selected seats'}
          </button>
          <ApiErrorMessage error={actionError} />
        </aside>
      </div>
    </div>
  );
}
