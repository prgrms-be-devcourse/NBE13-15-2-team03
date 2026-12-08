export interface ApiSuccess<T> {
  status: number
  data: T
}

export interface FieldError {
  field: string
  reason: string
}

export interface ApiErrorBody {
  status: number
  error: string
  message: string
  errors?: FieldError[]
  timestamp?: string
}

export interface PageData<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  hasNext: boolean
}

export interface TokenData {
  tokenType: string
  accessToken: string
  accessTokenExpiresIn: number
}

// 에러 응답을 담아 던지는 예외
export class ApiError extends Error {
  status: number
  code: string
  errors: FieldError[]

  constructor(status: number, code: string, message: string, errors: FieldError[] = []) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.errors = errors
  }

  fieldMap(): Record<string, string> {
    const map: Record<string, string> = {}
    for (const e of this.errors) map[e.field] ??= e.reason
    return map
  }
}
