import { useQuery } from '@tanstack/react-query'
import { Table } from 'antd'
import { Link } from 'react-router'
import { api } from '../api/client'
import type { Dashboard, Role } from '../api/types'
import type { StageCount } from '../api/work'
import { PageTitle, Won } from '../components/common'
import { GuidePdfLink, stageOf } from '../components/StageGuide'
import type { StageKey } from '../guide/content'
import { useSession } from '../session'

/** 업무흐름도.png의 배치를 따른다. [단계, 열, 행] */
const MAIN: [StageKey, number, number][] = [
  ['consult', 1, 2], ['screening', 2, 2], ['contract', 3, 2], ['order', 3, 3], ['execution', 4, 2], ['ledger', 4, 3], ['billing', 5, 3],
  ['asset', 3, 5], ['accounting', 4, 6],
]
const AFTER: StageKey[] = ['overdue', 'closeout', 'disposal', 'accrual']
const AGENCIES = [['신용정보원', '타사 대출·보증'], ['신용평가사', '신용점수·연체'], ['국세청·등기소', '소득·담보']]
const PARTNERS = [['판매사·에이전시', '영업수수료'], ['정비회사', '유지보수료'], ['보험회사', '보험료'], ['관공서·경찰서', '차세·범칙금']]
const MINE: Record<Role, StageKey[]> = {
  SALES: ['consult', 'contract'], SCREENER: ['screening'], APPROVER: ['screening'],
  OPERATIONS: ['order', 'execution', 'billing', 'overdue', 'closeout', 'asset', 'disposal', 'accrual'], ADMIN: [],
}
/** 건수가 처리 대기를 뜻하지 않는 단계. */
const UNIT: Partial<Record<StageKey, string>> = { ledger: '이용 중', asset: '보유', accrual: '되돌림 전', accounting: '오늘 전표' }
/** 그림의 화살표. 상자 사이의 빈 곳을 잇는다. 좌표는 5열 x 7행 격자의 칸 단위다. */
const ARROWS = [
  'M.9 1.5H1.07', 'M1.9 1.5H2.07', 'M2.9 1.5H3.07', 'M2.5 1.83V2.15', 'M2.9 2.3L3.07 1.75', 'M3.5 1.83V2.15', 'M3.9 2.5H4.07',
  'M.5 1.83V2.25', 'M4.5 2.17V1.7', 'M2.5 2.83V4.15', 'M3.5 2.83V5.15', 'M3.5 3.5H4.07', 'M1.5 1.17V.85', 'M1.5 1H.5V.85', 'M1.5 1H2.5V.85',
  ...[0.375, 1.125, 1.875, 2.625].map((x) => `M2.5 4.83V5.5H${x}V6.1`),
]

export default function FlowPage() {
  const { me, label } = useSession()
  const { data: counts } = useQuery({ queryKey: ['work', 'counts'], queryFn: () => api.get<StageCount[]>('/work/counts') })
  const { data: dashboard } = useQuery({ queryKey: ['dashboard'], queryFn: () => api.get<Dashboard>('/dashboard') })
  const total = (key: StageKey) => counts?.find((c) => c.stage === key)?.total ?? 0
  const node = (key: StageKey) => (
    <>
      <strong>{stageOf(key).title}</strong>
      <span className={total(key) && !UNIT[key] ? 'flow-count wait' : 'flow-count'}>{UNIT[key] ?? '대기'} {total(key)}건</span>
    </>
  )
  const className = (key: StageKey) => `flow-node${MINE[me.role].includes(key) ? ' mine' : ''}`
  const main = ([key, column, row]: (typeof MAIN)[number]) => (
    <Link key={key} to={`/${key}`} className={className(key)} style={{ gridArea: `${row} / ${column}` }}>{node(key)}</Link>
  )
  return (
    <>
      <PageTitle extra={<GuidePdfLink />}>업무흐름도</PageTitle>
      <p className="flow-intro">
        상담에서 회계까지 한 건이 지나가는 길입니다. 상자를 누르면 그 업무 화면으로 갑니다.
        {MINE[me.role].length > 0 && <> <span className="flow-key" /> 표시는 {label('ROLE', me.role)} 담당 업무입니다.</>}
      </p>
      <div className="flow">
        <svg className="flow-lines" viewBox="0 0 5 7" preserveAspectRatio="none" aria-hidden="true">
          <defs><marker id="tip" viewBox="0 0 8 8" refX="7" refY="4" markerWidth="7" markerHeight="7" markerUnits="strokeWidth" orient="auto"><path d="M0 0L8 4L0 8Z" /></marker></defs>
          {ARROWS.map((d) => <path key={d} d={d} vectorEffect="non-scaling-stroke" />)}
        </svg>
        {AGENCIES.map(([name, info], i) => (
          <Link key={name} to="/external-calls" className="flow-node outside" style={{ gridArea: `1 / ${i + 1}` }}><strong>{name}</strong><span>{info}</span></Link>
        ))}
        {MAIN.slice(0, 7).map(main)}
        <div className="flow-node after" style={{ gridArea: '4 / 4' }}><strong>사후관리</strong><span>실행 뒤의 관리</span></div>
        <div className="flow-group" style={{ gridArea: '4 / 5 / 6 / 6' }}>
          {AFTER.map((key) => <Link key={key} to={`/${key}`} className={className(key)}>{node(key)}</Link>)}
        </div>
        {MAIN.slice(7).map(main)}
        <div className="flow-docs" style={{ gridArea: '3 / 1' }}><Link to="/consult">조건표</Link><Link to="/consult">견적서</Link></div>
        <div className="flow-docs" style={{ gridArea: '2 / 5' }}><Link to="/billing">청구서</Link><Link to="/billing">계산서</Link></div>
        <div className="flow-partners" style={{ gridArea: '7 / 1 / 8 / 4' }}>
          {PARTNERS.map(([name, info]) => <Link key={name} to="/asset" className="flow-node outside"><strong>{name}</strong><span>{info}</span></Link>)}
        </div>
      </div>
      <h2 className="section-title">상품별 잔액</h2>
      <Table pagination={false} rowKey="productType" dataSource={dashboard?.portfolios} scroll={{ x: 'max-content' }} locale={{ emptyText: '실행된 계약이 없습니다' }} columns={[
        { title: '상품', render: (_, r) => label('PRODUCT_TYPE', r.productType) },
        { title: '계약 수', dataIndex: 'contractCount', align: 'right' },
        { title: '잔액', align: 'right', render: (_, r) => <Won value={r.balance} /> },
        { title: '연체 계약 잔액', align: 'right', render: (_, r) => <Won value={r.overdueBalance} /> },
        { title: '연체율', align: 'right', render: (_, r) => `${r.balance ? ((r.overdueBalance / r.balance) * 100).toFixed(2) : '0.00'}%` },
      ]} />
    </>
  )
}
