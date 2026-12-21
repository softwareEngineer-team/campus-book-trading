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

let csrfRequest: Promise<{ headerName: string; token: string }> | undefined

export async function write<T>(
  path: string,
  method: 'POST' | 'PUT',
  body?: FormData | object,
  key?: string,
): Promise<T> {
  // 并行写请求共享正在加载的令牌，避免首次设置 Cookie 时互相覆盖。
  const csrf = await (csrfRequest ??= get<{ headerName: string; token: string }>(
    '/auth/csrf',
  ).finally(() => {
    csrfRequest = undefined
  }))
  const headers = new Headers({ [csrf.headerName]: csrf.token })
  if (key) headers.set('Idempotency-Key', key)
  let payload: FormData | string | undefined
  if (body instanceof FormData) {
    payload = body
  } else if (body !== undefined) {
    headers.set('Content-Type', 'application/json')
    payload = JSON.stringify(body)
  }
  return request<T>(path, { method, headers, body: payload })
}

async function request<T>(path: string, options: RequestInit): Promise<T> {
  const headers = new Headers(options.headers)
  headers.set('Accept', 'application/json')
  let response: Response

  try {
    response = await fetch(`/api/v1${path}`, {
      ...options,
      credentials: 'same-origin',
      headers,
    })
  } catch {
    throw new ApiError('无法连接服务器，请检查网络或后端是否启动', 0, 'NETWORK_ERROR', null)
  }

  const requestId = response.headers.get('X-Request-Id')

  let result: unknown

  try {
    result = await response.json()
  } catch {
    throw unexpectedResponse(response.status, requestId)
  }

  if (!isApiResponse(result)) {
    throw unexpectedResponse(response.status, requestId)
  }

  if (!response.ok || result.code !== 'OK') {
    throw new ApiError(
      result.message || '请求失败',
      response.status,
      result.code || 'REQUEST_FAILED',
      result.requestId || requestId,
    )
  }

  return result.data as T
}

function unexpectedResponse(status: number, requestId: string | null): ApiError {
  if (status >= 500) {
    return new ApiError(
      `后端服务暂时无法访问，请检查后端是否已启动及代理端口（HTTP ${status}）`,
      status,
      'SERVER_UNAVAILABLE',
      requestId,
    )
  }
  if (status === 404 || (status >= 200 && status < 300)) {
    return new ApiError(
      `接口返回了意外内容，请检查 API 代理配置（HTTP ${status}）`,
      status,
      'INVALID_RESPONSE',
      requestId,
    )
  }
  return new ApiError(`接口请求失败（HTTP ${status}）`, status, 'INVALID_RESPONSE', requestId)
}

export function post<T>(path: string, body?: object): Promise<T> {
  return write<T>(path, 'POST', body)
}
