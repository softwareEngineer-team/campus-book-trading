export interface Listing {
  hasPending?: boolean
  canEdit?: boolean
  id: number
  title: string
  publisher: string
  price: string | number
  condition: 'NEAR_NEW' | 'LIGHTLY_USED' | 'HEAVILY_USED' | 'DAMAGED'
  status: 'ON_SALE' | 'RESERVED' | 'SOLD' | 'WITHDRAWN'
  seller: string
  sellerId?: number
  activeReservationId?: number | null
  author?: string | null
  edition?: string | null
  course?: string | null
  major?: string | null
  isbn?: string | null
  description?: string | null
  coverImageId?: number | null
  images?: { id: number; isCover: boolean; sortOrder: number }[]
  missingFields?: string[]
  subtitle?: string
  color?: string
  accent?: string
  coverLabel?: string
}
