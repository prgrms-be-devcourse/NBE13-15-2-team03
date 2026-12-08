import type { Role } from '../lib/labels.ts'
import { api } from './client.ts'
import type { TokenData } from './types.ts'

export interface SignupRequest {
  loginId: string
  password: string
  name: string
  nickname: string
  phone: string
  birthDate: string | null
  role: Role
}

export interface LoginData extends TokenData {
  user: { userId: number; nickname: string; role: Role }
}

export const signup = (body: SignupRequest) => api.post<{ userId: number }>('/api/auth/signup', { body })

export const login = (loginId: string, password: string) =>
  api.post<LoginData>('/api/auth/login', { body: { loginId, password } })

export const logout = () => api.post<null>('/api/auth/logout')
