import { createBrowserRouter } from 'react-router-dom'
import { RequireAuth } from './auth/RequireAuth.tsx'
import { RequireHost } from './auth/RequireHost.tsx'
import { GuestLayout } from './layouts/GuestLayout.tsx'
import { HostLayout } from './layouts/HostLayout.tsx'
import { DetailPage } from './pages/accommodation/DetailPage.tsx'
import { MainPage } from './pages/accommodation/MainPage.tsx'
import { LoginPage } from './pages/account/LoginPage.tsx'
import { ChatPage } from './pages/chat/ChatPage.tsx'
import { MyReservationsPage } from './pages/reservation/MyReservationsPage.tsx'
import { ReservationDetailPage } from './pages/reservation/ReservationDetailPage.tsx'
import { MyPage } from './pages/account/MyPage.tsx'
import { OAuthCallbackPage } from './pages/account/OAuthCallbackPage.tsx'
import { SignupPage } from './pages/account/SignupPage.tsx'
import { ComponentsPage } from './pages/dev/ComponentsPage.tsx'
import { HostBlocksPage } from './pages/host/HostBlocksPage.tsx'
import { HostEditPage } from './pages/host/HostEditPage.tsx'
import { HostHomePage } from './pages/host/HostHomePage.tsx'
import { HostReservationsPage } from './pages/host/HostReservationsPage.tsx'
import { HostRoomsPage } from './pages/host/HostRoomsPage.tsx'
import { PointsPage } from './pages/point/PointsPage.tsx'
import { MyReviewsPage } from './pages/review/MyReviewsPage.tsx'
import { TitlePage } from './pages/TitlePage.tsx'

const guest = (title: string) => <TitlePage title={title} area="guest" />
const host = (title: string) => <TitlePage title={title} area="host" />

export const router = createBrowserRouter([
  {
    element: <GuestLayout />,
    children: [
      { path: '/', element: <MainPage /> },
      { path: '/accommodations/:id', element: <DetailPage /> },
      { path: '/login', element: <LoginPage /> },
      { path: '/signup', element: <SignupPage /> },
      { path: '/oauth/callback', element: <OAuthCallbackPage /> },
      {
        element: <RequireAuth />,
        children: [
          { path: '/me', element: <MyPage /> },
          { path: '/reservations', element: <MyReservationsPage /> },
          { path: '/reservations/:id', element: <ReservationDetailPage /> },
          { path: '/reviews', element: <MyReviewsPage /> },
          { path: '/points', element: <PointsPage /> },
          { path: '/chats/:roomId?', element: <ChatPage area="guest" /> },
        ],
      },
      { path: '*', element: guest('페이지를 찾을 수 없어요') },
    ],
  },
  {
    element: <RequireHost />,
    children: [
      {
        path: '/host',
        element: <HostLayout />,
        children: [
          { index: true, element: <HostHomePage /> },
          { path: 'accommodations/new', element: <HostEditPage /> },
          { path: 'accommodations/:id/edit', element: <HostEditPage /> },
          { path: 'accommodations/:id/rooms', element: <HostRoomsPage /> },
          { path: 'accommodations/:id/reservations', element: <HostReservationsPage /> },
          { path: 'blocks', element: <HostBlocksPage /> },
          { path: 'chats/:roomId?', element: <ChatPage area="host" /> },
          { path: '*', element: host('페이지를 찾을 수 없어요') },
        ],
      },
    ],
  },
  { path: '/dev/components', element: <ComponentsPage /> },
])
