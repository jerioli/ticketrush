import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { eventsApi } from '../api/client';
import type { EventResponse } from '../api/types';
import { ApiErrorMessage } from '../components/ApiErrorMessage';
import { formatDate } from '../utils/format';

export function EventListPage() {
  const [events, setEvents] = useState<EventResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  useEffect(() => {
    void eventsApi.list()
      .then((page) => setEvents(page.content))
      .catch(setError)
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="page event-list-page">
      <section className="hero">
        <p className="eyebrow">Ticketing without the scramble</p>
        <h1>Find your next live moment.</h1>
        <p>Choose a seat, hold it for checkout, and see availability update as the room moves.</p>
      </section>
      <section className="section-block">
        <div className="section-title">
          <div>
            <p className="eyebrow">Now selling</p>
            <h2>Upcoming events</h2>
          </div>
          <span className="event-count">{events.length} listed</span>
        </div>
        <ApiErrorMessage error={error} />
        {loading && <div className="page-state">Loading events...</div>}
        {!loading && !error && events.length === 0 && <div className="empty-state">No events are available yet.</div>}
        <div className="event-grid">
          {events.map((event) => (
            <Link className="event-card" key={event.id} to={`/events/${event.id}`}>
              <div className="event-card-art" style={event.bannerUrl ? { backgroundImage: `url(${event.bannerUrl})` } : undefined}>
                <span className={`status-pill ${event.status.toLowerCase()}`}>{event.status.replace('_', ' ')}</span>
              </div>
              <div className="event-card-body">
                <p className="event-date">{formatDate(event.startsAt)}</p>
                <h3>{event.title}</h3>
                <p>{event.venueName ?? 'Venue to be announced'}</p>
                {event.waitingRoomEnabled && <span className="demand-badge">Waiting room enabled</span>}
              </div>
            </Link>
          ))}
        </div>
      </section>
    </div>
  );
}
