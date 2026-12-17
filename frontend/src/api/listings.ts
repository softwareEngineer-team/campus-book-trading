import { get } from './http'
import type { Listing } from '../types/listing'
export type { Listing } from '../types/listing'
export interface Group {
  items: Listing[]
  total: number
  page: number
  size: number
}
export interface SearchResult {
  strict: Group
  supplemental: Group
}
export interface PricingResult {
  count: number
  minimum: number | null
  maximum: number | null
  average: number | null
  items: Listing[]
  page: number
  size: number
}
export function searchListings(params: URLSearchParams) {
  return get<SearchResult>(`/listings?${params}`)
}
export function getListing(id: string) {
  return get<Listing>(`/listings/${encodeURIComponent(id)}`)
}
export function getPricing(params: URLSearchParams) {
  return get<PricingResult>(`/listings/pricing-reference?${params}`)
}
export const imageUrl = (id: number) => `/api/v1/images/${id}`
