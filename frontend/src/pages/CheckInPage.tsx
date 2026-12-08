import { useState } from 'react';
import { checkInApi } from '../api/client';
import type { TicketResponse } from '../api/types';
import { ApiErrorMessage } from '../components/ApiErrorMessage';

export function CheckInPage() {
  const [code, setCode] = useState('');
  const [ticket, setTicket] = useState<TicketResponse | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const submit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      setTicket(await checkInApi.submit(code.trim()));
    } catch (requestError) {
      setTicket(null);
      setError(requestError);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="page check-in-page">
      <section className="check-in-card">
        <p className="eyebrow">Organizer tools</p>
        <h1>Check in a guest</h1>
        <form onSubmit={(event) => void submit(event)}>
          <label>Ticket code<input autoFocus required value={code} onChange={(event) => setCode(event.target.value.toUpperCase())} /></label>
          <button className="button" disabled={submitting} type="submit">{submitting ? 'Checking in...' : 'Check in'}</button>
        </form>
        <ApiErrorMessage error={error} />
        {ticket && <div className="check-in-result"><strong>{ticket.seatLabel}</strong><span>{ticket.code}</span><span>{ticket.status.replace('_', ' ')}</span></div>}
      </section>
    </div>
  );
}
