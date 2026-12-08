import { useAccommodation } from '../../api/accommodations.ts'
import { useAuth } from '../../auth/authStore.ts'

// 숙소 상세(6.2)를 받아 내 숙소인지 확인한다
export function useOwnedAccommodation(id: string) {
  const { user } = useAuth()
  const { data, error, isPending } = useAccommodation(id)
  const denied = !!data && data.host.hostId !== user?.userId
  return { accommodation: denied ? undefined : data, error, isPending, denied }
}
