import type {
  EventResponse,
  LoginRequest,
  PageResponse,
  PaymentResponse,
  RegisterRequest,
  ReservationRequest,
  ReservationResponse,
  SeatMapResponse,
  TicketCategoryResponse,
  TicketResponse,
  TokenPairResponse,
  UserResponse,
  WaitingRoomResponse
} from './types';

const API_BASE = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api/v1';
const ACCESS_TOKEN_KEY = 'ticketrush_access_token';
const REFRESH_TOKEN_KEY = 'ticketrush_refresh_token';

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    message: string,
    public readonly details?: Record<string, unknown>
  ) {
    super(message);
  }
}

export const tokenStore = {
  getAccessToken: () => localStorage.getItem(ACCESS_TOKEN_KEY),
  getRefreshToken: () => localStorage.getItem(REFRESH_TOKEN_KEY),
  setTokens: (tokens: TokenPairResponse) => {
    localStorage.setItem(ACCESS_TOKEN_KEY, tokens.accessToken);
    localStorage.setItem(REFRESH_TOKEN_KEY, tokens.refreshToken);
  },
  clear: () => {
    localStorage.removeItem(ACCESS_TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
  }
};

export function newIdempotencyKey(): string {
  if (typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

async function toApiError(response: Response): Promise<ApiError> {
  const payload = await response.json().catch(() => null) as Record<string, unknown> | null;
  return new ApiError(
    response.status,
    typeof payload?.code === 'string' ? payload.code : 'REQUEST_FAILED',
    typeof payload?.message === 'string' ? payload.message : response.statusText,
    payload?.details as Record<string, unknown> | undefined
  );
}

async function refreshTokens(): Promise<boolean> {
  const refreshToken = tokenStore.getRefreshToken();
  if (!refreshToken) {
    return false;
  }

  const response = await fetch(`${API_BASE}/auth/refresh`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken })
  });
  if (!response.ok) {
    return false;
  }
  tokenStore.setTokens(await response.json() as TokenPairResponse);
  return true;
}

async function request<T>(
  path: string,
  init: RequestInit = {},
  retryAfterRefresh = true
): Promise<T> {
  const headers = new Headers(init.headers);
  const accessToken = tokenStore.getAccessToken();
  if (accessToken) {
    headers.set('Authorization', `Bearer ${accessToken}`);
  }

  const response = await fetch(`${API_BASE}${path}`, { ...init, headers });
  if (response.status === 401 && retryAfterRefresh && !path.startsWith('/auth/login')) {
    if (await refreshTokens()) {
      return request<T>(path, init, false);
    }
    tokenStore.clear();
  }
  if (!response.ok) {
    throw await toApiError(response);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return response.json() as Promise<T>;
}

function jsonRequest<T>(method: string, path: string, body?: unknown, headers?: HeadersInit): Promise<T> {
  const requestHeaders = new Headers(headers);
  if (body !== undefined) {
    requestHeaders.set('Content-Type', 'application/json');
  }
  return request<T>(path, {
    method,
    headers: requestHeaders,
    body: body === undefined ? undefined : JSON.stringify(body)
  });
}

export const authApi = {
  register: (input: RegisterRequest) => jsonRequest<UserResponse>('POST', '/auth/register', input),
  login: (input: LoginRequest) => jsonRequest<TokenPairResponse>('POST', '/auth/login', input),
  logout: () => jsonRequest<void>('POST', '/auth/logout', { refreshToken: tokenStore.getRefreshToken() }),
  me: () => request<UserResponse>('/auth/me')
};

export const eventsApi = {
  list: (page = 0, size = 20) => request<PageResponse<EventResponse>>(`/events?page=${page}&size=${size}`),
  get: (eventId: string) => request<EventResponse>(`/events/${eventId}`),
  categories: (eventId: string) => request<TicketCategoryResponse[]>(`/events/${eventId}/ticket-categories`),
  seatMap: (eventId: string) => request<SeatMapResponse>(`/events/${eventId}/seat-map`)
};

export const waitingRoomApi = {
  join: (eventId: string) => jsonRequest<WaitingRoomResponse>('POST', `/events/${eventId}/waiting-room/join`),
  status: (eventId: string) => request<WaitingRoomResponse>(`/events/${eventId}/waiting-room/status`)
};

export const reservationsApi = {
  create: (input: ReservationRequest, waitingRoomToken?: string | null) => jsonRequest<ReservationResponse>(
    'POST',
    '/reservations',
    input,
    {
      'Idempotency-Key': newIdempotencyKey(),
      ...(waitingRoomToken ? { 'X-Waiting-Room-Token': waitingRoomToken } : {})
    }
  ),
  get: (reservationId: string) => request<ReservationResponse>(`/reservations/${reservationId}`),
  cancel: (reservationId: string) => request<ReservationResponse>(`/reservations/${reservationId}`, {
    method: 'DELETE',
    headers: { 'Idempotency-Key': newIdempotencyKey() }
  })
};

export const paymentsApi = {
  confirm: (reservationId: string) => request<PaymentResponse>(`/reservations/${reservationId}/payment`, {
    method: 'POST',
    headers: { 'Idempotency-Key': newIdempotencyKey() }
  })
};

export const checkInApi = {
  submit: (code: string) => jsonRequest<TicketResponse>('POST', `/organizer/check-in/${encodeURIComponent(code)}`)
};
