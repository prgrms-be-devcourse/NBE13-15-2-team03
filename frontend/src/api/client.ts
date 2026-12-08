import { authStore } from '../auth/authStore.ts'
import { recordCall } from '../dev/apiLog.ts'
import { DEV_TOOLS } from '../dev/devTools.ts'
import { ApiError, type ApiErrorBody, type ApiSuccess, type TokenData } from './types.ts'

type QueryValue = string | number | boolean | null | undefined
export type Query = Record<string, QueryValue | QueryValue[]>

export interface RequestOptions {
  query?: Query
  body?: unknown
  signal?: AbortSignal
}

// 백엔드 주소. 프론트와 출처가 달라 직접 호출한다
export const API_BASE: string = import.meta.env.VITE_API_BASE || 'http://localhost:8080'

const AUTH_PATH = '/api/auth/'
const REISSUE_PATH = '/api/auth/reissue'
const LOGIN_ROUTE = '/login'

function buildUrl(path: string, query?: Query): string {
  if (!query) return path
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(query)) {
    for (const v of Array.isArray(value) ? value : [value]) {
      if (v !== null && v !== undefined && v !== '') params.append(key, String(v))
    }
  }
  const qs = params.toString()
  return qs ? `${path}?${qs}` : path
}

async function send(method: string, path: string, options: RequestOptions): Promise<Response> {
  const headers = new Headers()
  const token = authStore.get().accessToken
  if (token) headers.set('Authorization', `Bearer ${token}`)

  let body: BodyInit | undefined
  if (options.body instanceof FormData) {
    body = options.body
  } else if (options.body !== undefined) {
    headers.set('Content-Type', 'application/json')
    body = JSON.stringify(options.body)
  }

  const url = buildUrl(path, options.query)
  const startedAt = performance.now()
  try {
    const res = await fetch(API_BASE + url, {
      method,
      headers,
      body,
      credentials: 'include',
      signal: options.signal,
    })
    if (DEV_TOOLS) void recordCall(method, url, startedAt, res)
    return res
  } catch (e) {
    if (e instanceof DOMException && e.name === 'AbortError') throw e
    if (DEV_TOOLS) void recordCall(method, url, startedAt, null)
    throw new ApiError(0, 'NETWORK_ERROR', '서버에 연결할 수 없어요.')
  }
}

async function toError(res: Response): Promise<ApiError> {
  const body = (await res.json().catch(() => null)) as Partial<ApiErrorBody> | null
  return new ApiError(
    res.status,
    body?.error ?? 'UNKNOWN_ERROR',
    body?.message ?? `요청을 처리하지 못했어요. (HTTP ${res.status})`,
    body?.errors ?? [],
  )
}

async function unwrap<T>(res: Response): Promise<T> {
  if (!res.ok) throw await toError(res)
  const body = (await res.json().catch(() => null)) as ApiSuccess<T> | null
  return (body?.data ?? null) as T
}

let reissuing: Promise<void> | null = null

// Refresh 쿠키로 Access 토큰을 다시 받는다. 동시에 불려도 요청은 하나만 보낸다
export function reissue(): Promise<void> {
  reissuing ??= send('POST', REISSUE_PATH, {})
    .then((res) => unwrap<TokenData>(res))
    .then((data) => authStore.setToken(data.accessToken, data.accessTokenExpiresIn))
    .finally(() => {
      reissuing = null
    })
  return reissuing
}

function toLogin() {
  authStore.clear()
  if (window.location.pathname !== LOGIN_ROUTE) window.location.assign(LOGIN_ROUTE)
}

async function request<T>(method: string, path: string, options: RequestOptions = {}): Promise<T> {
  const res = await send(method, path, options)
  if (res.status !== 401 || path.startsWith(AUTH_PATH)) return unwrap<T>(res)

  try {
    await reissue()
  } catch {
    toLogin()
    throw await toError(res)
  }
  const retried = await send(method, path, options)
  if (retried.status === 401) toLogin()
  return unwrap<T>(retried)
}

// 공통 응답 포맷을 풀어 data 만 돌려주는 API 클라이언트
export const api = {
  get: <T>(path: string, options?: RequestOptions) => request<T>('GET', path, options),
  post: <T>(path: string, options?: RequestOptions) => request<T>('POST', path, options),
  patch: <T>(path: string, options?: RequestOptions) => request<T>('PATCH', path, options),
  delete: <T>(path: string, options?: RequestOptions) => request<T>('DELETE', path, options),
}
