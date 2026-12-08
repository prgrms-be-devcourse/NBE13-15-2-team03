import { useSyncExternalStore } from 'react'
import type { Role } from '../lib/labels.ts'

export interface AuthUser {
  userId: number
  loginId: string
  nickname: string
  role: Role
}

export interface AuthState {
  accessToken: string | null
  expiresAt: number | null
  user: AuthUser | null
}

const EMPTY: AuthState = { accessToken: null, expiresAt: null, user: null }

let state: AuthState = EMPTY
const listeners = new Set<() => void>()

function set(next: AuthState) {
  state = next
  listeners.forEach((l) => l())
}

// Access 토큰과 로그인 사용자를 메모리에만 보관하는 저장소
export const authStore = {
  get: () => state,
  subscribe(listener: () => void) {
    listeners.add(listener)
    return () => {
      listeners.delete(listener)
    }
  },
  setToken(accessToken: string, expiresInSeconds: number) {
    set({ ...state, accessToken, expiresAt: Date.now() + expiresInSeconds * 1000 })
  },
  setUser(user: AuthUser | null) {
    set({ ...state, user })
  },
  clear() {
    set(EMPTY)
  },
}

export function useAuth(): AuthState {
  return useSyncExternalStore(authStore.subscribe, authStore.get)
}
