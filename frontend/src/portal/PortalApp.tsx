import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Button, ConfigProvider, Flex, Spin } from 'antd'
import type { ReactNode } from 'react'
import { Link, Navigate, NavLink, Route, Routes, useLocation } from 'react-router'
import { ApiError, api } from '../api/client'
import ApplicationPage from './ApplicationPage'
import ContractPage from './ContractPage'
import { PortalContext, usePortal } from './context'
import { JoinPage, LoginPage } from './AccountPages'
import LeasePage from './LeasePage'
import LoanPage from './LoanPage'
import { HomePage, MyPage } from './MyPages'
import type { MyInfo, PublicInfo } from './types'
import './portal.css'

function Private({ children }: { children: ReactNode }) {
  const { me } = usePortal()
  const { pathname } = useLocation()
  return me ? children : <Navigate to="/my/login" replace state={{ from: pathname }} />
}

function Header() {
  const { me } = usePortal()
  const client = useQueryClient()
  const logout = async () => {
    await api.post('/my/auth/logout')
    client.clear()
    window.location.assign('/my')
  }
  return (
    <header className="my-head">
      <div>
        <Link to="/my" className="my-logo">가상캐피탈</Link>
        <nav aria-label="주요 메뉴">
          <NavLink to="/my/lease">차량리스</NavLink>
          <NavLink to="/my/loan">기업대출</NavLink>
          {me && <NavLink to="/my/finance">내 금융</NavLink>}
        </nav>
        {me
          ? <Flex align="center" gap={8}><span className="small">{me.name}님</span><Button size="small" onClick={logout}>로그아웃</Button></Flex>
          : <Link to="/my/login"><Button type="primary">로그인</Button></Link>}
      </div>
    </header>
  )
}

export default function PortalApp() {
  const me = useQuery({ queryKey: ['my', 'me'], queryFn: () => api.get<MyInfo>('/my/auth/me') })
  const info = useQuery({ queryKey: ['my', 'info'], queryFn: () => api.get<PublicInfo>('/my/public/info') })
  // 직원으로 로그인한 브라우저(403)도 고객 화면에서는 로그인 전으로 본다.
  const failed = info.error ?? (me.error instanceof ApiError && [401, 403].includes(me.error.status) ? null : me.error)
  return (
    <ConfigProvider theme={{ token: { colorPrimary: '#0b6b4f', colorLink: '#0b6b4f', fontSize: 16, controlHeight: 42, borderRadius: 8, colorText: '#14241e' } }}>
      <div className="my">
        {failed ? <Alert type="error" showIcon title="지금은 서비스를 이용할 수 없습니다" description="잠시 후 다시 시도해 주세요." style={{ margin: 24 }} />
          : me.isLoading || !info.data ? <Flex justify="center" style={{ padding: 80 }}><Spin size="large" /></Flex> : (
            <PortalContext.Provider value={{ me: me.data, info: info.data }}>
              <Header />
              <main className="my-main">
                <Routes>
                  <Route path="/my" element={<HomePage />} />
                  <Route path="/my/lease" element={<LeasePage />} />
                  <Route path="/my/loan" element={<LoanPage />} />
                  <Route path="/my/login" element={<LoginPage />} />
                  <Route path="/my/join" element={<JoinPage />} />
                  <Route path="/my/finance" element={<Private><MyPage /></Private>} />
                  <Route path="/my/applications/:id" element={<Private><ApplicationPage /></Private>} />
                  <Route path="/my/contracts/:id" element={<Private><ContractPage /></Private>} />
                  <Route path="*" element={<Navigate to="/my" replace />} />
                </Routes>
              </main>
              <footer className="my-foot">학습용 가상 서비스입니다. 실제 금융상품이 아니며 실제 개인정보를 입력하지 마세요. 업무 기준일 {info.data.businessDate}</footer>
            </PortalContext.Provider>
          )}
      </div>
    </ConfigProvider>
  )
}
