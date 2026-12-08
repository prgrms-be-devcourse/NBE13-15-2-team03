import styles from './ErrorCode.module.css'

interface ErrorCodeProps {
  status: number
  code: string
}

// 에러 모달에 HTTP 상태와 error 코드를 고정폭 글꼴로 보여 준다
export function ErrorCode({ status, code }: ErrorCodeProps) {
  return (
    <code className={styles.code}>
      {status} {code}
    </code>
  )
}
