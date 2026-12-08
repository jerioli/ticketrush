import http from 'k6/http';
import { check, fail, sleep } from 'k6';

const API_BASE = __ENV.API_BASE_URL || 'http://localhost:8080/api/v1';
const VUS = Number(__ENV.VUS || 10);
const RUN_ID = Date.now();

export const options = {
  scenarios: {
    reserve_seats: {
      executor: 'per-vu-iterations',
      vus: VUS,
      iterations: 1,
      maxDuration: '2m'
    }
  },
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<1500']
  }
};

export function setup() {
  const response = http.get(`${API_BASE}/events?size=100`);
  if (!check(response, { 'event catalog returns 200': (result) => result.status === 200 })) {
    fail(`Could not load the event catalog: ${response.status}`);
  }
  const event = response.json('content').find((item) => item.slug === 'ticketrush-demo-night');
  if (!event) {
    fail('Seeded TicketRush demo event was not found. Start the stack with SEED_DEMO_DATA=true.');
  }
  return { eventId: event.id };
}

export default function (data) {
  const email = `load-${RUN_ID}-${__VU}@ticketrush.local`;
  const password = 'LoadPass123!';
  const account = JSON.stringify({ email, password, fullName: `Load User ${__VU}` });
  const register = http.post(`${API_BASE}/auth/register`, account, jsonHeaders());
  if (!check(register, { 'register succeeds': (result) => result.status === 201 })) {
    return;
  }

  const login = http.post(`${API_BASE}/auth/login`, JSON.stringify({ email, password }), jsonHeaders());
  if (!check(login, { 'login succeeds': (result) => result.status === 200 })) {
    return;
  }
  const accessToken = login.json('accessToken');
  const authorizationHeaders = jsonHeaders({ Authorization: `Bearer ${accessToken}` });

  const waitingRoom = http.post(
    `${API_BASE}/events/${data.eventId}/waiting-room/join`,
    null,
    authorizationHeaders
  );
  if (!check(waitingRoom, { 'waiting room admits user': (result) => result.status === 200 && result.json('status') === 'ADMITTED' })) {
    return;
  }

  const seatMap = http.get(`${API_BASE}/events/${data.eventId}/seat-map`);
  if (!check(seatMap, { 'seat map loads': (result) => result.status === 200 })) {
    return;
  }
  const availableSeats = seatMap.json('sections').flatMap((section) => section.seats)
    .filter((seat) => seat.status === 'AVAILABLE');
  const seat = availableSeats[(__VU - 1) % availableSeats.length];
  if (!seat) {
    fail('No available demo seat was found.');
  }

  const reservationKey = `${RUN_ID}-reserve-${__VU}-${__ITER}`;
  const reserve = http.post(
    `${API_BASE}/reservations`,
    JSON.stringify({ eventId: data.eventId, seatIds: [seat.id] }),
    jsonHeaders({
      Authorization: `Bearer ${accessToken}`,
      'Idempotency-Key': reservationKey,
      'X-Waiting-Room-Token': waitingRoom.json('token')
    })
  );
  check(reserve, { 'reservation succeeds without oversell': (result) => result.status === 201 });

  if (reserve.status === 201) {
    const reservationId = reserve.json('id');
    const release = http.del(
      `${API_BASE}/reservations/${reservationId}`,
      null,
      jsonHeaders({
        Authorization: `Bearer ${accessToken}`,
        'Idempotency-Key': `${RUN_ID}-release-${__VU}-${__ITER}`
      })
    );
    check(release, { 'reservation release succeeds': (result) => result.status === 200 });
  }
  sleep(0.1);
}

function jsonHeaders(extra = {}) {
  return { headers: { 'Content-Type': 'application/json', ...extra } };
}
