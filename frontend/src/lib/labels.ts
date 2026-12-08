export type AccommodationType = 'HOTEL' | 'MOTEL' | 'PENSION' | 'RESORT' | 'POOL_VILLA' | 'CAMPING'
export type Region =
  | 'SEOUL'
  | 'BUSAN'
  | 'DAEGU'
  | 'INCHEON'
  | 'GWANGJU'
  | 'DAEJEON'
  | 'ULSAN'
  | 'SEJONG'
  | 'GYEONGGI'
  | 'GANGWON'
  | 'CHUNGBUK'
  | 'CHUNGNAM'
  | 'JEONBUK'
  | 'JEONNAM'
  | 'GYEONGBUK'
  | 'GYEONGNAM'
  | 'JEJU'
export type RoomGrade = 'STANDARD' | 'DELUXE' | 'SUITE'
export type PaymentMethod = 'CARD' | 'BANK_TRANSFER' | 'KAKAO_PAY'
export type PaymentStatus = 'READY' | 'PAID' | 'FAILED' | 'CANCELLED'
export type ReservationStatus = 'PENDING' | 'CONFIRMED' | 'CANCELLED' | 'FAILED'
export type PointType = 'EARN' | 'USE' | 'REFUND'
export type Role = 'GUEST' | 'HOST' | 'ADMIN'
export type FeatureTarget = 'ACCOMMODATION' | 'ROOM'
export type FeatureCategory = 'AMENITY' | 'FACILITY' | 'SERVICE'
export type AccommodationSort = 'LATEST' | 'PRICE_ASC' | 'PRICE_DESC'
export type ReviewSort = 'LATEST' | 'RATING_DESC' | 'RATING_ASC'

export type BadgeTone = 'warn' | 'positive' | 'muted' | 'neutral' | 'dark'

export interface BadgeSpec {
  label: string
  tone: BadgeTone
}

export const ACCOMMODATION_TYPE_LABEL: Record<AccommodationType, string> = {
  HOTEL: '호텔',
  MOTEL: '모텔',
  PENSION: '펜션',
  RESORT: '리조트',
  POOL_VILLA: '풀빌라',
  CAMPING: '캠핑',
}

export const REGION_LABEL: Record<Region, string> = {
  SEOUL: '서울',
  BUSAN: '부산',
  DAEGU: '대구',
  INCHEON: '인천',
  GWANGJU: '광주',
  DAEJEON: '대전',
  ULSAN: '울산',
  SEJONG: '세종',
  GYEONGGI: '경기',
  GANGWON: '강원',
  CHUNGBUK: '충북',
  CHUNGNAM: '충남',
  JEONBUK: '전북',
  JEONNAM: '전남',
  GYEONGBUK: '경북',
  GYEONGNAM: '경남',
  JEJU: '제주',
}

export const FEATURE_CATEGORY_LABEL: Record<FeatureCategory, string> = {
  FACILITY: '시설',
  SERVICE: '서비스',
  AMENITY: '비품',
}

export const ROOM_GRADES: RoomGrade[] = ['STANDARD', 'DELUXE', 'SUITE']

export const PAYMENT_METHOD_LABEL: Record<PaymentMethod, string> = {
  CARD: '카드',
  BANK_TRANSFER: '계좌이체',
  KAKAO_PAY: '카카오페이',
}

export const ACCOMMODATION_SORT_LABEL: Record<AccommodationSort, string> = {
  LATEST: '최신순',
  PRICE_ASC: '낮은 가격순',
  PRICE_DESC: '높은 가격순',
}

export const REVIEW_SORT_LABEL: Record<ReviewSort, string> = {
  LATEST: '최신순',
  RATING_DESC: '평점 높은순',
  RATING_ASC: '평점 낮은순',
}

export const RESERVATION_BADGE: Record<ReservationStatus, BadgeSpec> = {
  PENDING: { label: '결제 대기', tone: 'warn' },
  CONFIRMED: { label: '예약 확정', tone: 'positive' },
  CANCELLED: { label: '취소됨', tone: 'muted' },
  FAILED: { label: '결제 기한 만료', tone: 'muted' },
}

export const POINT_BADGE: Record<PointType, BadgeSpec> = {
  EARN: { label: '적립', tone: 'positive' },
  USE: { label: '사용', tone: 'muted' },
  REFUND: { label: '환불', tone: 'dark' },
}

export const ROLE_BADGE: Record<Role, BadgeSpec> = {
  GUEST: { label: 'GUEST', tone: 'neutral' },
  HOST: { label: 'HOST', tone: 'dark' },
  ADMIN: { label: 'ADMIN', tone: 'dark' },
}

export const PAYMENT_BADGE: Record<PaymentStatus, BadgeSpec> = {
  READY: { label: 'READY', tone: 'warn' },
  PAID: { label: 'PAID', tone: 'positive' },
  FAILED: { label: 'FAILED', tone: 'warn' },
  CANCELLED: { label: 'CANCELLED', tone: 'muted' },
}

export function roomSaleBadge(available: boolean): BadgeSpec {
  return available ? { label: '판매 중', tone: 'positive' } : { label: '판매 중지', tone: 'warn' }
}

// Record 의 키와 표시 문구를 Select·Segmented 용 옵션 목록으로 바꾼다
export function toOptions<T extends string>(labels: Record<T, string>): { value: T; label: string }[] {
  return (Object.keys(labels) as T[]).map((value) => ({ value, label: labels[value] }))
}

export function regionLabel(region: string): string {
  return REGION_LABEL[region as Region] ?? region
}

export function formatNumber(amount: number): string {
  return amount.toLocaleString('ko-KR')
}

export function formatWon(amount: number): string {
  return `${amount.toLocaleString('ko-KR')}원`
}

export function formatPoint(amount: number): string {
  return `${amount.toLocaleString('ko-KR')}P`
}
