export type EventStatus =
  | 'DRAFT'
  | 'PUBLISHED'
  | 'ON_SALE'
  | 'SOLD_OUT'
  | 'COMPLETED'
  | 'CANCELLED';

export type SeatStatus = 'AVAILABLE' | 'RESERVED' | 'SOLD' | 'UNAVAILABLE';
export type TicketCategoryCode = 'VIP' | 'PREMIUM' | 'REGULAR' | 'GENERAL_ADMISSION';
export type ReservationStatus = 'ACTIVE' | 'CONFIRMED' | 'EXPIRED' | 'CANCELLED';
export type PaymentStatus = 'PENDING' | 'SUCCEEDED' | 'FAILED';
export type TicketStatus = 'VALID' | 'CHECKED_IN' | 'VOID';
export type WaitingRoomStatus = 'NOT_REQUIRED' | 'NOT_JOINED' | 'QUEUED' | 'ADMITTED';

export interface PageResponse<T> {
  content: T[];
  number: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface UserResponse {
  id: string;
  email: string;
  fullName?: string | null;
  status: string;
  roles: string[];
  createdAt: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  fullName?: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface TokenPairResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  accessTokenExpiresAt: string;
  refreshTokenExpiresAt: string;
}

export interface EventResponse {
  id: string;
  title: string;
  slug: string;
  description?: string | null;
  bannerUrl?: string | null;
  venueId: string;
  venueName?: string | null;
  startsAt: string;
  endsAt: string;
  saleStartAt: string;
  saleEndAt: string;
  status: EventStatus;
  maxPerCustomer: number;
  currency: string;
  waitingRoomEnabled: boolean;
  waitingRoomCapacity?: number | null;
  createdAt: string;
}

export interface TicketCategoryResponse {
  id: string;
  name: string;
  categoryCode: TicketCategoryCode;
  priceMinor: number;
  currency: string;
  description?: string | null;
}

export interface SeatDto {
  id: string;
  label: string;
  sectionName: string;
  rowLabel: string;
  seatNumber: number;
  categoryCode: TicketCategoryCode;
  priceMinor: number;
  status: SeatStatus;
}

export interface SeatSectionDto {
  sectionId: string;
  sectionName: string;
  seats: SeatDto[];
}

export interface SeatMapResponse {
  eventId: string;
  eventStatus: EventStatus;
  serverNow: string;
  sections: SeatSectionDto[];
  totalSeats: number;
  availableSeats: number;
}

export interface ReservedSeatDto {
  seatId: string;
  label: string;
  categoryName: string;
  categoryCode: TicketCategoryCode;
  priceMinor: number;
}

export interface ReservationResponse {
  id: string;
  eventId: string;
  status: ReservationStatus;
  expiresAt: string;
  serverNow: string;
  seats: ReservedSeatDto[];
  totalMinor: number;
}

export interface ReservationRequest {
  eventId: string;
  seatIds: string[];
}

export interface TicketResponse {
  id: string;
  code: string;
  eventId: string;
  seatLabel: string;
  status: TicketStatus;
}

export interface PaymentResponse {
  id: string;
  reservationId: string;
  provider: string;
  providerPaymentId: string;
  amountMinor: number;
  currency: string;
  status: PaymentStatus;
  tickets: TicketResponse[];
}

export interface WaitingRoomResponse {
  eventId: string;
  status: WaitingRoomStatus;
  position?: number | null;
  token?: string | null;
  expiresAt?: string | null;
}

export interface SeatUpdateMessage {
  type: string;
  aggregateId: string;
  payload: Record<string, unknown>;
}
