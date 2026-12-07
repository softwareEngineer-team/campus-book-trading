import { get } from './http'

export interface SystemStatus {
  application: string
  database: string
}

export function getSystemStatus(): Promise<SystemStatus> {
  return get<SystemStatus>('/system/status')
}