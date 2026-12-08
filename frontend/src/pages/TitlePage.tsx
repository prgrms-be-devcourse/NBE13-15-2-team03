import styles from './TitlePage.module.css'

interface TitlePageProps {
  title: string
  area: 'guest' | 'host'
}

// 화면을 구현하기 전까지 제목만 보여 주는 빈 페이지
export function TitlePage({ title, area }: TitlePageProps) {
  return (
    <main className={styles[area]}>
      <h1 className={styles.title}>{title}</h1>
    </main>
  )
}
