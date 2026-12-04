import { useSyncExternalStore } from 'react'

export interface ApiCall {
  id: number
  at: number
  method: string
  path: string
  ok: boolean
  label: string
  ms: number | null
}

const LIMIT = 50
const STATUS_TEXT: Record<number, string> = { 200: 'OK', 201: 'Created', 204: 'No Content' }

let calls: ApiCall[] = []
let nextId = 1
const listeners = new Set<() => void>()

// API 클라이언트가 보낸 호출을 최신순으로 모아 개발 도구 바에 넘긴다
export const apiLog = {
  get: () => calls,
  subscribe(listener: () => void) {
    listeners.add(listener)
    return () => {
      listeners.delete(listener)
    }
  },
  add(call: Omit<ApiCall, 'id'>) {
    calls = [{ ...call, id: nextId++ }, ...calls].slice(0, LIMIT)
    listeners.forEach((l) => l())
  },
}

// 응답을 읽어 상태 코드와 에러 코드를 기록한다
export async function recordCall(method: string, path: string, startedAt: number, res: Response | null) {
  const ms = Math.round(performance.now() - startedAt)
  const base = { at: Date.now(), method, path, ms }
  if (!res) return apiLog.add({ ...base, ok: false, label: 'NETWORK_ERROR' })
  let text = STATUS_TEXT[res.status] ?? res.statusText
  if (!res.ok) {
    const body = (await res.clone().json().catch(() => null)) as { error?: string } | null
    text = body?.error ?? text
  }
  apiLog.add({ ...base, ok: res.ok, label: `${res.status} ${text}`.trim() })
}

// 실시간 연결로 받은 푸시를 호출 기록에 한 줄로 남긴다
export function recordPush(destination: string, label: string) {
  apiLog.add({ at: Date.now(), method: 'WS', path: destination, ok: true, label, ms: null })
}

export function useApiLog(): ApiCall[] {
  return useSyncExternalStore(apiLog.subscribe, apiLog.get)
}
