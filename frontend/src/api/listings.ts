import { get, write } from './http'
import type { BookCondition, ListingStatus } from '../data/demo'

export interface Listing {
  id: number
  seller: string
  title: string
  publisher: string
  author: string | null
  edition: string | null
  isbn: string | null
  course: string | null
  major: string | null
  description: string | null
  price: number
  condition: BookCondition
  status: ListingStatus
  coverId: number | null
  hasPending: boolean
}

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

interface PricingReference {
  count: number
  minPrice: number | string | null
  maxPrice: number | string | null
  averagePrice: number | string | null
  items?: { id: number; edition: string | null; condition: BookCondition; price: number | string }[]
}

export const imageUrl = (id: number) => `/api/v1/images/${id}`

export const listingDetail = (id: string | number) => get<ListingDetail>(`/listings/${id}`)

export function myListings(status: ListingStatus | '', page: number) {
  const query = new URLSearchParams({ page: String(page), size: '20' })
  if (status) query.set('status', status)
  return get<ListingPage>(`/me/listings?${query}`)
}

export function pricingReference(title: string, publisher: string) {
  return get<PricingReference>(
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
