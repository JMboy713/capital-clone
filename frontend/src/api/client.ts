export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

const csrfToken = () =>
  decodeURIComponent(document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] ?? '')

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const response = await fetch(`/api${path}`, init)
  const text = await response.text()
  if (!response.ok) {
    let message = response.status === 403 ? '이 업무를 처리할 권한이 없습니다.' : `요청을 처리하지 못했습니다. (${response.status})`
    try {
      message = JSON.parse(text).detail ?? message
    } catch {
      // 본문이 없는 오류는 기본 메시지를 쓴다.
    }
    throw new ApiError(response.status, message)
  }
  return (text ? JSON.parse(text) : undefined) as T
}

export const api = {
  get: <T>(path: string) => request<T>(path),
  post: <T>(path: string, body: unknown = {}) =>
    request<T>(path, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrfToken() },
      body: JSON.stringify(body),
    }),
  /** 고객은 '/my/auth', 직원은 '/auth' 로 로그인한다. */
  login: (username: string, password: string, base = '/auth') =>
    request<void>(`${base}/login`, {
      method: 'POST',
      headers: { 'X-XSRF-TOKEN': csrfToken() },
      body: new URLSearchParams({ username, password }),
    }),
}
