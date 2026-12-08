import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { useEffect } from 'react';
import type { SeatUpdateMessage } from '../api/types';

const WEBSOCKET_URL = import.meta.env.VITE_WS_URL ?? 'http://localhost:8080/ws';

export function useSeatUpdates(eventId: string | undefined, onUpdate: () => void) {
  useEffect(() => {
    if (!eventId) {
      return;
    }

    const client = new Client({
      reconnectDelay: 5000,
      webSocketFactory: () => new SockJS(WEBSOCKET_URL) as unknown as WebSocket
    });
    client.onConnect = () => {
      client.subscribe(`/topic/events/${eventId}/seats`, (frame) => {
        JSON.parse(frame.body) as SeatUpdateMessage;
        onUpdate();
      });
    };
    client.activate();

    return () => {
      void client.deactivate();
    };
  }, [eventId, onUpdate]);
}
