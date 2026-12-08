import { useNavigate } from 'react-router-dom'
import { useAllMyAccommodations } from '../../api/host.ts'
import { ApiError } from '../../api/types.ts'
import { Button } from '../../components/Button.tsx'
import { EmptyState } from '../../components/EmptyState.tsx'
import { EMPTY_ICON } from '../../components/emptyIcons.ts'
import { NoticeModal } from '../../components/NoticeModal.tsx'
import styles from './Host.module.css'

// 호스트 화면 사이를 오갈 때 쓰는 숙소 선택 상자
export function AccommodationPicker({ id, page }: { id: string; page: 'rooms' | 'reservations' }) {
  const navigate = useNavigate()
  const { data } = useAllMyAccommodations()
  const listed = data?.content.some((a) => String(a.accommodationId) === id)

  return (
    <select
      aria-label="숙소 선택"
      className={styles.pick}
      value={id}
      onChange={(e) => navigate(`/host/accommodations/${e.target.value}/${page}`)}
    >
      {!listed && <option value={id}>숙소 {id}</option>}
      {data?.content.map((a) => (
        <option key={a.accommodationId} value={a.accommodationId}>
          {a.name}
        </option>
      ))}
    </select>
  )
}

interface HostProblemProps {
  error: unknown
  denied?: boolean
}

// 숙소를 볼 수 없을 때: 남의 숙소면 안내 모달, 없는 숙소면 빈 상태
export function HostProblem({ error, denied }: HostProblemProps) {
  const navigate = useNavigate()
  const code = error instanceof ApiError ? error.code : null

  if (denied || code === 'NOT_ACCOMMODATION_OWNER' || code === 'FORBIDDEN') {
    return (
      <NoticeModal
        open
        onClose={() => navigate('/host', { replace: true })}
        title="내 숙소가 아니에요"
        body="직접 등록한 숙소만 관리할 수 있어요."
        status={403}
        code={code ?? 'NOT_ACCOMMODATION_OWNER'}
      />
    )
  }
  const missing = code === 'ACCOMMODATION_NOT_FOUND'
  return (
    <EmptyState
      icon={EMPTY_ICON.house}
      title={missing ? '숙소를 찾을 수 없어요' : '숙소를 불러오지 못했어요'}
      body={missing ? '삭제됐거나 없는 숙소예요.' : '잠시 뒤에 다시 시도해 주세요.'}
      action={
        <Button variant="outline" to="/host" style={{ padding: '0 22px' }}>
          내 숙소 보기
        </Button>
      }
    />
  )
}
