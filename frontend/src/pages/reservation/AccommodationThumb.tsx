import { useAccommodation } from '../../api/accommodations.ts'
import { Photo } from '../../components/Photo.tsx'

interface AccommodationThumbProps {
  accommodationId: number
  alt: string
  className?: string
}

// 예약 응답에는 사진이 없어 숙소 상세(6.2)의 대표 이미지를 가져와 보여 준다
export function AccommodationThumb({ accommodationId, alt, className }: AccommodationThumbProps) {
  const { data } = useAccommodation(String(accommodationId))
  return <Photo src={data?.imageUrls[0]} alt={alt} className={className} />
}
