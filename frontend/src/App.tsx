import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Button, Flex, Layout, Menu, Spin, Tag, Typography } from 'antd'
import { lazy, Suspense } from 'react'
import { Link, Navigate, Route, Routes, useLocation } from 'react-router'
import { ApiError, api } from './api/client'
import type { Me } from './api/types'
import ApplicationDetailPage from './pages/applications/ApplicationDetailPage'
import ApplicationsPage from './pages/applications/ApplicationsPage'
import CorporateFormPage from './pages/applications/CorporateFormPage'
import ContractDetailPage from './pages/contracts/ContractDetailPage'
import ContractsPage from './pages/contracts/ContractsPage'
import CustomersPage from './pages/CustomersPage'
import FlowPage from './pages/FlowPage'
import LoginPage from './pages/LoginPage'
import { ClosingPage, ExternalCallsPage, JournalsPage, ProductsPage } from './pages/OperationsPages'
import { AccrualPage, AssetListPage, AssetPage, DisposalPage } from './pages/work/AssetPages'
import { BillingListPage, BillingPage, OverdueListPage, OverduePage } from './pages/work/BillingPages'
import { CloseoutListPage, CloseoutPage } from './pages/work/CloseoutPages'
import ConsultPage from './pages/work/ConsultPage'
import { ExecutionListPage, ExecutionPage, OrderListPage, OrderPage } from './pages/work/ExecutePages'
import { SignListPage, SignPage } from './pages/work/SignPages'
import { SessionProvider, useSession } from './session'

const PortalApp = lazy(() => import('./portal/PortalApp'))

/** 업무흐름도의 순서대로 묶는다. */
const MENU: { title: string; items: [string, string][] }[] = [
  { title: '계약 전', items: [['/consult', '상담/견적'], ['/screening', '가계약/심사'], ['/contract', '계약확정']] },
  { title: '실행', items: [['/order', '발주/선급자산'], ['/execution', '실행'], ['/ledger', '실행원장/상환스케줄'], ['/billing', '청구/입금']] },
  { title: '사후관리', items: [['/overdue', '연체관리'], ['/closeout', '중도상환/만기/해지'], ['/disposal', '매각/감가상각'], ['/accrual', '수익보정']] },
  { title: '물건·회계', items: [['/asset', '물건관리'], ['/accounting', '회계정보']] },
  { title: '공통', items: [['/customers', '고객'], ['/closing', '일마감'], ['/external-calls', '외부기관 호출'], ['/products', '상품·전결 기준']] },
]
/** 상세 화면이 속한 메뉴. */
const PARENT: Record<string, string> = { applications: 'screening', contracts: 'ledger' }

function Shell() {
  const { me, reference, label } = useSession()
  const client = useQueryClient()
  const { pathname } = useLocation()
  const root = pathname.split('/')[1]
  const selected = `/${PARENT[root] ?? root}`
  const logout = async () => {
    await api.post('/auth/logout')
    client.clear()
    window.location.assign('/')
  }
  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Layout.Sider breakpoint="lg" collapsedWidth={0} theme="light" width={212} zeroWidthTriggerStyle={{ top: 6 }} style={{ zIndex: 2 }}>
        <Typography.Title level={5} style={{ padding: '16px 16px 8px', margin: 0 }}><Link to="/" style={{ color: 'inherit' }}>캐피탈 여신업무</Link></Typography.Title>
        <Menu mode="inline" selectedKeys={[selected]} items={[
          { key: '/', label: <Link to="/">업무흐름도</Link> },
          ...MENU.map((g) => ({ key: g.title, type: 'group' as const, label: g.title, children: g.items.map(([key, text]) => ({ key, label: <Link to={key}>{text}</Link> })) })),
        ]} />
      </Layout.Sider>
      <Layout>
        <Layout.Header className="app-header" style={{ background: '#fff', padding: '8px 24px', height: 'auto', lineHeight: 'normal' }}>
          <Flex justify="space-between" align="center" wrap gap={8}>
            <span>업무 기준일 <strong className="num">{reference.businessDate}</strong></span>
            <Flex align="center" gap={8}>
              <Tag color="blue">{label('ROLE', me.role)}</Tag>{me.name}
              <Button size="small" onClick={logout}>로그아웃</Button>
            </Flex>
          </Flex>
        </Layout.Header>
        <Layout.Content style={{ padding: 24, minWidth: 0 }}>
          <Routes>
            <Route path="/" element={<FlowPage />} />
            <Route path="/consult" element={<ConsultPage />} />
            <Route path="/screening" element={<ApplicationsPage />} />
            <Route path="/applications/new/corporate" element={<CorporateFormPage />} />
            <Route path="/applications/:id" element={<ApplicationDetailPage />} />
            <Route path="/contract" element={<SignListPage />} />
            <Route path="/contract/:id" element={<SignPage />} />
            <Route path="/order" element={<OrderListPage />} />
            <Route path="/order/:id" element={<OrderPage />} />
            <Route path="/execution" element={<ExecutionListPage />} />
            <Route path="/execution/:id" element={<ExecutionPage />} />
            <Route path="/ledger" element={<ContractsPage />} />
            <Route path="/contracts/:id" element={<ContractDetailPage />} />
            <Route path="/billing" element={<BillingListPage />} />
            <Route path="/billing/:id" element={<BillingPage />} />
            <Route path="/overdue" element={<OverdueListPage />} />
            <Route path="/overdue/:id" element={<OverduePage />} />
            <Route path="/closeout" element={<CloseoutListPage />} />
            <Route path="/closeout/:id" element={<CloseoutPage />} />
            <Route path="/asset" element={<AssetListPage />} />
            <Route path="/asset/:id" element={<AssetPage />} />
            <Route path="/disposal" element={<DisposalPage />} />
            <Route path="/accrual" element={<AccrualPage />} />
            <Route path="/accounting" element={<JournalsPage />} />
            <Route path="/customers" element={<CustomersPage />} />
            <Route path="/closing" element={<ClosingPage />} />
            <Route path="/external-calls" element={<ExternalCallsPage />} />
            <Route path="/products" element={<ProductsPage />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </Layout.Content>
        <Layout.Footer style={{ textAlign: 'center' }}>학습용 시스템입니다. 외부기관 응답은 모두 가상 데이터입니다.</Layout.Footer>
      </Layout>
    </Layout>
  )
}

/** /my 는 고객 화면, 나머지는 직원 화면이다. */
export default function App() {
  const { pathname } = useLocation()
  const customer = pathname === '/my' || pathname.startsWith('/my/')
  return customer ? <Suspense fallback={null}><PortalApp /></Suspense> : <StaffApp />
}

function StaffApp() {
  const { data: me, error, isLoading } = useQuery({ queryKey: ['me'], queryFn: () => api.get<Me>('/auth/me') })
  const loading = <Flex justify="center" align="center" style={{ minHeight: '100vh' }}><Spin size="large" /></Flex>
  if (isLoading) return loading
  if (error && !(error instanceof ApiError && [401, 403].includes(error.status))) {
    return <Alert type="error" showIcon title="서버에 연결할 수 없습니다" description="백엔드가 실행 중인지 확인하세요." style={{ margin: 24 }} />
  }
  if (!me) return <LoginPage />
  return <SessionProvider me={me} fallback={loading}><Shell /></SessionProvider>
}
