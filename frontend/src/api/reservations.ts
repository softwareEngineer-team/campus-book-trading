import { get, post } from './http'

export const statusLabels = {
  PENDING: '待确认',
  REJECTED: '已拒绝',
  CANCELLED: '已取消',
  CONFIRMED: '已确认',
  COMPLETED: '已完成',
}
export interface Reservation {
  id: number
  listingId: number
  title: string
  price: number
  sellerId: number
  buyerId: number
  seller: string
  buyer: string
  status: keyof typeof statusLabels
  createdAt: string
  cancelReason?: string | null
}

export function applyReservation(id: number) {
  return post<Reservation>(`/listings/${id}/reservations`)
}

export function getReservations(
  role: 'BUYER' | 'SELLER',
  status: string,
  page: number,
  size: number,
) {
  const params = new URLSearchParams({ role, page: String(page), size: String(size) })
  if (status) params.set('status', status)
  return get<{ items: Reservation[]; total: number }>(`/me/reservations?${params}`)
}

export function getReservation(id: string) {
  return get<Reservation>(`/reservations/${encodeURIComponent(id)}`)
}

export function respond(id: number, action: 'cancel' | 'reject') {
  return post<Reservation>(`/reservations/${id}/${action}`)
}
