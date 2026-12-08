import { useQuery } from '@tanstack/react-query'
import type { Role } from '../lib/labels.ts'
import { api } from './client.ts'

export interface Me {
  userId: number
  loginId: string
  name: string
  nickname: string
  phone: string | null
  birthDate: string | null
  role: Role
  socialProviders: string[]
  createdAt: string
}

export type UpdateMeRequest = Partial<Pick<Me, 'name' | 'nickname'>> & {
  phone?: string
  birthDate?: string
}

export const ME_KEY = ['users', 'me']

export const getMe = () => api.get<Me>('/api/users/me')

export const updateMe = (body: UpdateMeRequest) => api.patch<Me>('/api/users/me', { body })

export const changePassword = (currentPassword: string, newPassword: string) =>
  api.patch<null>('/api/users/me/password', { body: { currentPassword, newPassword } })

export const withdraw = () => api.delete<null>('/api/users/me')

export function useMe() {
  return useQuery({ queryKey: ME_KEY, queryFn: getMe })
}
