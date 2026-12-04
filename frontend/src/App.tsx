import { QueryClientProvider } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { RouterProvider } from 'react-router-dom'
import { DevBar } from './dev/DevBar.tsx'
import { DEV_TOOLS } from './dev/devTools.ts'
import { bootstrap } from './auth/session.ts'
import { startChatSocket } from './chat/chatSocket.ts'
import { queryClient } from './queryClient.ts'
import { router } from './routes.tsx'

export default function App() {
  const [booted, setBooted] = useState(false)

  useEffect(() => {
    bootstrap().finally(() => setBooted(true))
  }, [])

  useEffect(() => startChatSocket(), [])

  if (!booted) return null

  return (
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
      {DEV_TOOLS && <DevBar />}
    </QueryClientProvider>
  )
}
