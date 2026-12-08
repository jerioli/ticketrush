import { useCallback, useEffect, useState } from 'react';
import { waitingRoomApi } from '../api/client';
import type { WaitingRoomResponse } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { formatDate } from '../utils/format';
import { ApiErrorMessage } from './ApiErrorMessage';

interface WaitingRoomPanelProps {
  eventId: string;
  enabled: boolean;
  value: WaitingRoomResponse | null;
  onChange: (response: WaitingRoomResponse | null) => void;
}

export function WaitingRoomPanel({ eventId, enabled, value, onChange }: WaitingRoomPanelProps) {
  const { user } = useAuth();
  const [error, setError] = useState<unknown>(null);
  const [loading, setLoading] = useState(false);

  const refresh = useCallback(async () => {
    if (!user || !enabled) {
      return;
    }
    setLoading(true);
    setError(null);
    try {
      onChange(await waitingRoomApi.status(eventId));
    } catch (requestError) {
      setError(requestError);
    } finally {
      setLoading(false);
    }
  }, [enabled, eventId, onChange, user]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  if (!enabled) {
    return null;
  }

  const join = async () => {
    setLoading(true);
    setError(null);
    try {
      onChange(await waitingRoomApi.join(eventId));
    } catch (requestError) {
      setError(requestError);
    } finally {
      setLoading(false);
    }
  };

  return (
    <aside className="waiting-room">
      <div>
        <p className="eyebrow">High demand event</p>
        <h2>Waiting room</h2>
      </div>
      {!user && <p>Log in to join the waiting room and reserve seats.</p>}
      {user && value?.status === 'ADMITTED' && <>
        <p>You are admitted. Your reservation access expires at {value.expiresAt ? formatDate(value.expiresAt) : 'soon'}.</p>
        <button className="button button-quiet" disabled={loading} type="button" onClick={() => void refresh()}>Refresh access</button>
      </>}
      {user && value?.status === 'QUEUED' && <>
        <p>You are in line{value.position ? ` at position ${value.position}` : ''}.</p>
        <button className="button button-quiet" disabled={loading} type="button" onClick={() => void refresh()}>Check status</button>
      </>}
      {user && (!value || value.status === 'NOT_REQUIRED' || value.status === 'NOT_JOINED') && <button className="button" disabled={loading} type="button" onClick={() => void join()}>Join waiting room</button>}
      <ApiErrorMessage error={error} />
    </aside>
  );
}
