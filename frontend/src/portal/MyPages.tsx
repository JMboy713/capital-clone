import { useQuery } from '@tanstack/react-query'
import { Alert, Spin } from 'antd'
import { Link } from 'react-router'
import { api } from '../api/client'
import type { ProductType } from '../api/types'
import { won } from '../components/common'
import { usePortal } from './context'
import { Badge } from './parts'
import { CONTRACT, PROGRESS, type MyApplication, type MyContract } from './types'

export function HomePage() {
  const { info } = usePortal()
  const rates = (...types: ProductType[]) => {
    const list = info.products.filter((p) => types.includes(p.productType))
    return `연 ${Math.min(...list.map((p) => p.minRate))}% ~ ${Math.max(...list.map((p) => p.maxRate))}%`
  }
  return (
    <>
      <div>
        <h1>매달 얼마를 내는지부터 확인하세요</h1>
        <p className="sub" style={{ marginTop: 10 }}>조건을 바꿔 보고, 마음에 들면 그대로 신청할 수 있습니다.</p>
      </div>
      <div className="my-entry">
        <Link to="/my/lease">
          <h2>차량리스</h2>
          <p className="sub">차를 사지 않고 매달 이용료를 내며 탑니다. 만기에는 반납, 인수, 재리스 중에서 고릅니다.</p>
          <p className="rate">{rates('FINANCE_LEASE', 'OPERATING_LEASE')} · 월 리스료 계산</p>
        </Link>
        <Link to="/my/loan">
          <h2>기업대출</h2>
          <p className="sub">법인의 운전자금과 시설자금을 빌려드립니다. 갚는 방식에 따라 매달 내는 돈이 달라집니다.</p>
          <p className="rate">{rates('CORPORATE_LOAN')} · 월 납입액 계산</p>
        </Link>
      </div>
      <MyFinance />
    </>
  )
}

export const MyPage = () => <><h1>내 금융</h1><MyFinance detailed /></>

function MyFinance({ detailed = false }: { detailed?: boolean }) {
  const { me } = usePortal()
  const contracts = useQuery({ queryKey: ['my', 'contracts'], queryFn: () => api.get<MyContract[]>('/my/contracts'), enabled: !!me })
  const applications = useQuery({ queryKey: ['my', 'applications'], queryFn: () => api.get<MyApplication[]>('/my/applications'), enabled: !!me })
  if (!me) return null
  const error = contracts.error ?? applications.error
  if (error) return <Alert type="error" title={error.message} />
  if (!contracts.data || !applications.data) return <Spin />
  // 계약으로 이어진 신청은 계약 목록에서 보여 준다.
  const pending = applications.data.filter((a) => a.progress !== 'CONTRACTED')
  if (!contracts.data.length && !pending.length) {
    return detailed ? <div className="my-panel">아직 이용 중인 상품이 없습니다. <Link to="/my/lease">월 리스료 계산해 보기</Link></div> : null
  }
  return (
    <>
      {pending.length > 0 && (
        <section className="my-panel">
          <h2>신청 현황</h2>
          {pending.map((a) => (
            <Link key={a.applicationId} to={`/my/applications/${a.applicationId}`} className="my-item">
              <span><strong>{a.lease?.vehicleName ?? a.productName}</strong> <Badge {...PROGRESS[a.progress]} /><br />
                <span className="sub small">{a.productName} · {a.applicationDate} 신청</span></span>
              <span className="money">{won(a.requestAmount)}</span>
            </Link>
          ))}
        </section>
      )}
      {contracts.data.length > 0 && (
        <section className="my-panel">
          <h2>내 계약</h2>
          {contracts.data.map((c) => (
            <Link key={c.contractId} to={`/my/contracts/${c.contractId}`} className="my-item">
              <span><strong>{c.vehicleName ?? c.productName}</strong> <Badge {...CONTRACT[c.status]} /><br />
                <span className="sub small">{c.productName} · {c.contractNo}</span></span>
              <span className="money">
                {c.due?.total ? <>지금 낼 금액 {won(c.due.total)}</> : c.next ? <>{c.next.dueDate}에 {won(c.next.payment)}</> : null}
              </span>
            </Link>
          ))}
        </section>
      )}
    </>
  )
}
