import { Client } from '@stomp/stompjs'
import { useSyncExternalStore } from 'react'
import type { ChatPush } from '../api/chat.ts'
import { API_BASE, reissue } from '../api/client.ts'
import { ApiError } from '../api/types.ts'
import { authStore } from '../auth/authStore.ts'
import { recordPush } from '../dev/apiLog.ts'
import { DEV_TOOLS } from '../dev/devTools.ts'
import { applyPush, resync } from './chatSync.ts'

export type ChatSocketStatus = 'idle' | 'connecting' | 'connected' | 'reconnecting' | 'stopped'

const WS_URL = API_BASE.replace(/^http/, 'ws') + '/ws'
const DESTINATION = '/user/queue/chat'
const RECONNECT_DELAY = 5000
const EXPIRY_MARGIN = 10_000
const MAX_REJECTIONS = 2

let status: ChatSocketStatus = 'idle'
let client: Client | null = null
let userId: number | null = null
const listeners = new Set<() => void>()

function setStatus(next: ChatSocketStatus) {
  if (status === next) return
  status = next
  listeners.forEach((l) => l())
}

function subscribe(listener: () => void) {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

// 받은 푸시를 캐시에 반영하고 개발 도구 바에 남긴다
function receive(body: string) {
  const push = JSON.parse(body) as ChatPush
  if (DEV_TOOLS) recordPush(DESTINATION, `방 ${push.roomId} · 메시지 ${push.data.messageId}`)
  applyPush(push)
}

// 토큰을 재발급한다. 서버에 닿지 못한 경우는 다음 재연결 때 다시 시도하도록 통과시킨다
function renew(): Promise<boolean> {
  return reissue().then(
    () => true,
    (e: unknown) => e instanceof ApiError && e.status === 0,
  )
}

// 연결을 만들고 끊기면 다시 붙도록 켠다. 연결 직전에 토큰이 낡았으면 재발급하고, 안 되면 멈춘다
function connect() {
  let rejections = 0
  let connectedBefore = false

  const next = new Client({
    brokerURL: WS_URL,
    reconnectDelay: RECONNECT_DELAY,
    beforeConnect: async (self) => {
      const { expiresAt } = authStore.get()
      const stale = rejections > 0 || !expiresAt || expiresAt - Date.now() < EXPIRY_MARGIN
      const usable = rejections < MAX_REJECTIONS && (!stale || (await renew()))
      if (!usable) {
        if (client === self) setStatus('stopped')
        void self.deactivate()
        return
      }
      self.connectHeaders = { Authorization: `Bearer ${authStore.get().accessToken}` }
    },
    onConnect: () => {
      if (client !== next) return
      rejections = 0
      next.subscribe(DESTINATION, (frame) => receive(frame.body))
      setStatus('connected')
      if (connectedBefore) void resync().catch(() => undefined)
      connectedBefore = true
    },
    onStompError: () => {
      rejections += 1
    },
    onWebSocketClose: () => {
      if (client === next && next.active) setStatus('reconnecting')
    },
  })

  client = next
  setStatus('connecting')
  next.activate()
}

function disconnect() {
  const prev = client
  client = null
  setStatus('idle')
  void prev?.deactivate()
}

// 로그인한 사용자가 바뀌었을 때만 연결을 새로 맞춘다. 토큰만 바뀐 경우는 그대로 둔다
function follow() {
  const next = authStore.get().user?.userId ?? null
  if (next === userId) return
  userId = next
  disconnect()
  if (next !== null) connect()
}

// 로그인해 있는 동안 실시간 연결을 유지한다. 돌려준 함수를 부르면 멈춘다
export function startChatSocket(): () => void {
  const unsubscribe = authStore.subscribe(follow)
  follow()
  return () => {
    unsubscribe()
    userId = null
    disconnect()
  }
}

export function useChatSocketStatus(): ChatSocketStatus {
  return useSyncExternalStore(subscribe, () => status)
}
