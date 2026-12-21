import { get, write } from './http'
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

import type { BookCondition, ListingStatus } from '../data/demo'
export interface ListingInput {
  title: string
  publisher: string
  author: string
  edition: string
  isbn: string
  course: string
  major: string
  description: string
  price: number
  condition: BookCondition
  photoIds: number[]
  coverId: number
}

export interface ListingPhoto {
  id: number
  url: string
  cover: boolean
}

export interface ListingDetail {
  listing: Listing
  photos: ListingPhoto[]
  canEdit: boolean
}

interface ListingPage {
  items: Listing[]
  total: number
}

export function myListings(status: ListingStatus | '', page: number) {
  const query = new URLSearchParams({ page: String(page), size: '20' })
  if (status) query.set('status', status)
  return get<ListingPage>(`/me/listings?${query}`)
}

export function pricingReference(title: string, publisher: string) {
  return get<PricingResult>(
    `/listings/pricing-reference?${new URLSearchParams({ title, publisher })}`,
  )
}

export function uploadListingPhoto(file: File) {
  const form = new FormData()
  form.append('file', file)
  return write<{ id: number; url: string }>('/uploads/images', 'POST', form)
}

export function saveListing(input: ListingInput, id?: string, key?: string) {
  return write<{ id: number }>(
    id ? `/listings/${id}` : '/listings',
    id ? 'PUT' : 'POST',
    input,
    key,
  )
}

export function closeListing(id: number, action: 'withdraw' | 'mark-sold', key: string) {
  return write<{ id: number }>(`/listings/${id}/${action}`, 'POST', undefined, key)
}

// Adapt the single public detail contract for the editing form.
export async function listingDetail(id: string | number): Promise<ListingDetail> {
  const listing = await getListing(String(id))
  return {
    listing,
    photos: (listing.images ?? []).map(p => ({ id: p.id, cover: p.isCover, url: imageUrl(p.id) })),
    canEdit: listing.canEdit === true,
  }
}
