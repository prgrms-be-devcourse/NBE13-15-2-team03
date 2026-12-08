import { api } from './client.ts'

// 이미지 1장을 올리고 imageUrls 에 넣을 URL 을 받는다
export async function uploadImage(file: File): Promise<string> {
  const form = new FormData()
  form.append('file', file)
  const data = await api.post<{ imageUrl: string }>('/api/images', { body: form })
  return data.imageUrl
}
