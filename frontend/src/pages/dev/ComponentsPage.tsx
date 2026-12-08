import { useState, type ReactNode } from 'react'
import { Badge } from '../../components/Badge.tsx'
import { Button, type ButtonSize, type ButtonVariant } from '../../components/Button.tsx'
import { ErrorCode } from '../../components/ErrorCode.tsx'
import { Input } from '../../components/Input.tsx'
import { Modal } from '../../components/Modal.tsx'
import { Pagination } from '../../components/Pagination.tsx'
import { Segmented } from '../../components/Segmented.tsx'
import { Select } from '../../components/Select.tsx'
import {
  ACCOMMODATION_SORT_LABEL,
  ACCOMMODATION_TYPE_LABEL,
  PAYMENT_METHOD_LABEL,
  POINT_BADGE,
  REGION_LABEL,
  RESERVATION_BADGE,
  REVIEW_SORT_LABEL,
  ROLE_BADGE,
  ROOM_GRADES,
  roomSaleBadge,
  toOptions,
  type AccommodationSort,
} from '../../lib/labels.ts'
import styles from './ComponentsPage.module.css'

const COLORS = [
  'ink',
  'sub',
  'line',
  'line-soft',
  'bg',
  'card',
  'primary',
  'primary-soft',
  'primary-text',
  'accent',
  'positive-soft',
  'positive',
  'dim',
]

const VARIANTS: { variant: ButtonVariant; label: string }[] = [
  { variant: 'primary', label: '주 버튼' },
  { variant: 'black', label: '검정 버튼' },
  { variant: 'outline', label: '테두리 버튼' },
  { variant: 'soft', label: '옅은 테두리 버튼' },
  { variant: 'text', label: '글자 버튼' },
]

const SIZES: ButtonSize[] = ['sm', 'md', 'lg']

const BADGES = [
  ...Object.values(RESERVATION_BADGE),
  { label: 'PAID', tone: 'positive' as const },
  ...Object.values(POINT_BADGE),
  roomSaleBadge(true),
  roomSaleBadge(false),
  ROLE_BADGE.GUEST,
  ROLE_BADGE.HOST,
  { label: ACCOMMODATION_TYPE_LABEL.HOTEL, tone: 'neutral' as const },
  { label: ACCOMMODATION_TYPE_LABEL.RESORT, tone: 'dark' as const },
  ...ROOM_GRADES.map((g) => ({ label: g, tone: 'neutral' as const })),
]

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className={styles.section}>
      <h2 className={styles.sectionTitle}>{title}</h2>
      {children}
    </section>
  )
}

// 공용 컴포넌트를 한 화면에 모아 보는 개발용 페이지
export function ComponentsPage() {
  const [sort, setSort] = useState<AccommodationSort>('LATEST')
  const [page, setPage] = useState(0)
  const [modal, setModal] = useState<'form' | 'alert' | null>(null)

  return (
    <main className={styles.page}>
      <h1 className={styles.title}>공용 컴포넌트</h1>

      <Section title="색 토큰">
        <div className={styles.swatches}>
          {COLORS.map((c) => (
            <div key={c} className={styles.swatch}>
              <span className={styles.chip} style={{ background: `var(--${c})` }} />
              <code>--{c}</code>
            </div>
          ))}
        </div>
      </Section>

      <Section title="글꼴">
        <p className={styles.fontTitle}>Jua 32px 페이지 제목 304호</p>
        <p className={styles.plain}>Noto Sans KR 15px 본문. 안내문은 "~해요" 체로 써요.</p>
        <p className={styles.plain}>
          <code>ui-monospace 409 RESERVATION_DATE_CONFLICT</code>
        </p>
      </Section>

      <Section title="Button">
        {SIZES.map((size) => (
          <div key={size} className={styles.row}>
            <code className={styles.tag}>{size}</code>
            {VARIANTS.map((v) => (
              <Button key={v.variant} variant={v.variant} size={size}>
                {v.label}
              </Button>
            ))}
            <Button size={size} disabled>
              비활성
            </Button>
          </div>
        ))}
        <div className={styles.row}>
          <code className={styles.tag}>block</code>
          <Button variant="outline" size="lg" block>
            취소
          </Button>
          <Button size="lg" block>
            변경하기
          </Button>
        </div>
        <div className={styles.row}>
          <code className={styles.tag}>to</code>
          <Button variant="soft" size="sm" to="/">
            링크로 그린 버튼
          </Button>
        </div>
      </Section>

      <Section title="Badge">
        <div className={styles.row}>
          {BADGES.map((b, i) => (
            <Badge key={i} tone={b.tone}>
              {b.label}
            </Badge>
          ))}
        </div>
        <div className={styles.row}>
          <code className={styles.tag}>sm</code>
          <Badge size="sm" tone="warn">
            결제 대기
          </Badge>
          <Badge size="sm" tone="positive">
            예약 확정
          </Badge>
          <Badge size="sm" tone="muted">
            취소됨
          </Badge>
          <ErrorCode status={409} code="RESERVATION_DATE_CONFLICT" />
        </div>
      </Section>

      <Section title="Input">
        <div className={styles.grid}>
          <Input label="아이디" placeholder="영문 소문자·숫자 4~20자" />
          <Input label="새 비밀번호" type="password" defaultValue="newpass1234" hint="8~64자, 영문과 숫자 포함" />
          <Input
            label="현재 비밀번호"
            type="password"
            defaultValue="wrongpass1"
            error="현재 비밀번호가 맞지 않아요."
          />
          <Input label="생년월일" type="date" defaultValue="1998-05-17" />
          <Input label="비활성" defaultValue="minjun_k" disabled />
        </div>
      </Section>

      <Section title="Select">
        <div className={styles.grid}>
          <Select label="지역 (시·도)" placeholder="전체 지역" options={toOptions(REGION_LABEL)} />
          <Select label="결제 수단" options={toOptions(PAYMENT_METHOD_LABEL)} />
          <Select label="숙소 유형" options={toOptions(ACCOMMODATION_TYPE_LABEL)} error="숙소 유형을 골라 주세요." />
        </div>
        <div className={styles.row}>
          <code className={styles.tag}>pill</code>
          <Select aria-label="리뷰 정렬" shape="pill" options={toOptions(REVIEW_SORT_LABEL)} />
        </div>
      </Section>

      <Section title="Segmented">
        <div className={styles.row}>
          <Segmented label="정렬" options={toOptions(ACCOMMODATION_SORT_LABEL)} value={sort} onChange={setSort} />
          <code>{sort}</code>
        </div>
      </Section>

      <Section title="Pagination">
        <Pagination page={page} totalPages={7} onChange={setPage} />
        <p className={styles.plain}>
          <code>page={page}</code>
        </p>
      </Section>

      <Section title="Modal">
        <div className={styles.row}>
          <Button variant="black" size="sm" onClick={() => setModal('form')}>
            폼 모달 열기
          </Button>
          <Button variant="black" size="sm" onClick={() => setModal('alert')}>
            안내 모달 열기
          </Button>
        </div>
      </Section>

      <Modal open={modal === 'form'} onClose={() => setModal(null)} title="비밀번호 변경" width={400}>
        <Input label="현재 비밀번호" type="password" />
        <Input label="새 비밀번호" type="password" hint="8~64자, 영문과 숫자 포함" />
        <p className={styles.note}>변경하면 모든 기기에서 로그아웃돼요.</p>
        <div className={styles.modalActions}>
          <Button variant="outline" size="lg" block onClick={() => setModal(null)}>
            취소
          </Button>
          <Button size="lg" block onClick={() => setModal(null)}>
            변경하기
          </Button>
        </div>
      </Modal>

      <Modal
        open={modal === 'alert'}
        onClose={() => setModal(null)}
        title="이미 예약된 날짜예요"
        width={480}
        padding={32}
        align="center"
        alert
        hideClose
      >
        <p className={styles.plain}>다른 날짜를 골라 다시 예약해 주세요.</p>
        <ErrorCode status={409} code="RESERVATION_DATE_CONFLICT" />
        <div className={styles.modalActions}>
          <Button variant="soft" size="lg" block onClick={() => setModal(null)}>
            닫기
          </Button>
          <Button variant="black" size="lg" block onClick={() => setModal(null)}>
            다시 예약하기
          </Button>
        </div>
      </Modal>
    </main>
  )
}
