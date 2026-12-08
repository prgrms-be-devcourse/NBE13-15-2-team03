import { useState, type ChangeEvent } from 'react'
import { uploadImage } from '../api/images.ts'
import { ApiError } from '../api/types.ts'

export const IMAGE_ACCEPT = 'image/jpeg,image/png,image/webp'

function uploadMessage(e: unknown): string {
  if (!(e instanceof ApiError)) return '사진을 올리지 못했어요.'
  const code = `(${e.status} ${e.code})`
  if (e.code === 'FILE_TOO_LARGE') return `방금 고른 파일은 5MB를 넘어 올리지 못했어요. ${code}`
  if (e.code === 'INVALID_FILE_TYPE') return `jpg, png, webp 파일만 올릴 수 있어요. ${code}`
  return `사진을 올리지 못했어요. 잠시 뒤에 다시 시도해 주세요. ${code}`
}

// 고른 파일을 한 장씩 올려 URL 목록에 붙인다. limit 을 넘는 파일은 버린다
export function useImageUploads(initial: string[], limit: number) {
  const [images, setImages] = useState(initial)
  const [uploading, setUploading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function onFiles(e: ChangeEvent<HTMLInputElement>) {
    const files = Array.from(e.target.files ?? []).slice(0, limit - images.length)
    e.target.value = ''
    if (files.length === 0) return
    setUploading(true)
    setError(null)
    for (const file of files) {
      try {
        const url = await uploadImage(file)
        setImages((prev) => [...prev, url])
      } catch (err) {
        setError(uploadMessage(err))
      }
    }
    setUploading(false)
  }

  const remove = (url: string) => setImages((prev) => prev.filter((u) => u !== url))

  // from 번째 사진을 to 번째 자리로 옮긴다
  function move(from: number, to: number) {
    setImages((prev) => {
      const next = [...prev]
      next.splice(to, 0, ...next.splice(from, 1))
      return next
    })
  }

  return { images, uploading, error, full: images.length >= limit, onFiles, remove, move }
}
