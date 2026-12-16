// 与后端 ApiResponse 的字段对应
export interface ApiResponse<T> {
  code: string
  message: string
  data: T
  requestId: string | null
}

// 页面可读取 HTTP 状态、业务错误码和请求编号
export class ApiError extends Error {
  constructor(
    message: string,
    public readonly status: number,
    public readonly code: string,
    public readonly requestId: string | null,
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

// 检查响应是否符合后端统一格式
function isApiResponse(value: unknown): value is ApiResponse<unknown> {
  if (typeof value !== 'object' || value === null) {
    return false
  }

  return (
    'code' in value &&
    typeof value.code === 'string' &&
    'message' in value &&
    typeof value.message === 'string' &&
    'data' in value &&
    'requestId' in value &&
    (value.requestId === null || typeof value.requestId === 'string')
  )
}

export function get<T>(path: string): Promise<T> {
  return request<T>(path, { method: 'GET' })
}

export async function post<T>(path: string, body?: object): Promise<T> {
  // 登录和退出后令牌会被清除，每次写入前取当前的 CSRF 令牌。
  const csrf = await get<{ headerName: string; token: string }>('/auth/csrf')
  return request<T>(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
    body: JSON.stringify(body),
  })
}

async function request<T>(path: string, options: RequestInit): Promise<T> {
  let response: Response

  try {
    response = await fetch(`/api/v1${path}`, {
      ...options,
      credentials: 'same-origin',
      headers: {
        Accept: 'application/json',
        ...options.headers,
      },
    })
  } catch {
    throw new ApiError('无法连接服务器，请检查网络或后端是否启动', 0, 'NETWORK_ERROR', null)
  }

  const requestId = response.headers.get('X-Request-Id')

  let result: unknown

  try {
    result = await response.json()
  } catch {
    throw new ApiError('服务器返回的数据格式异常', response.status, 'INVALID_RESPONSE', requestId)
  }

  if (!isApiResponse(result)) {
    throw new ApiError('服务器响应不符合约定格式', response.status, 'INVALID_RESPONSE', requestId)
  }

  if (!response.ok || result.code !== 'OK') {
    throw new ApiError(result.message, response.status, result.code, result.requestId)
  }

  return result.data as T
}
