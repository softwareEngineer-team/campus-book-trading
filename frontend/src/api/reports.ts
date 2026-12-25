import { get, post } from './http'

export const listingViolations = {
  FALSE_LISTING: '虚假教材信息',
  MISLEADING_DESCRIPTION: '误导性描述',
  IRRELEVANT_CONTENT: '无关内容',
}
export const userViolations = {
  MALICIOUS_TRADING: '恶意交易',
  ABUSIVE_COMMUNICATION: '不当言论',
}
export const violationLabels: Record<string, string> = { ...listingViolations, ...userViolations }

export type ReportTarget =
  | { targetType: 'LISTING'; targetListingId: number }
  | { targetType: 'USER'; targetUserId: number; reservationId: number }

export interface Report {
  id: number
  targetType: 'LISTING' | 'USER'
  violationType: string
  reason: string
  status: 'PENDING' | 'PROCESSED'
  result: 'SUBSTANTIATED' | 'UNSUBSTANTIATED' | null
  resolutionNote: string | null
  createdAt: string
}

export function submitReport(target: ReportTarget, violationType: string, reason: string) {
  return post<Report>('/reports', { ...target, violationType, reason })
}

export function getReports(page: number) {
  return get<{ items: Report[]; total: number }>(`/me/reports?page=${page}&size=12`)
}

export function getReport(id: number) {
  return get<Report>(`/reports/${id}`)
}
