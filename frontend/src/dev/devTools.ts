// 개발 도구(호출 로그, 시드 계정 빠른 로그인)를 보여 줄지. 개발 서버에서는 항상 켠다
export const DEV_TOOLS: boolean = import.meta.env.DEV || import.meta.env.VITE_DEV_TOOLS === 'true'
