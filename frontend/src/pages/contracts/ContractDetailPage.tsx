import { useQuery } from '@tanstack/react-query'
import { Alert, Card, Descriptions, Flex, Spin, Table, Tabs, Tag } from 'antd'
import { Link, useParams } from 'react-router'
import { api } from '../../api/client'
import type { ContractDetail, ScheduleRow } from '../../api/types'
import { CodeTag, HistoryTable, PageTitle, Won } from '../../components/common'
import Journey from '../../components/Journey'
import JournalTable from '../../components/JournalTable'
import StageGuide, { stageOf } from '../../components/StageGuide'
import type { StageKey } from '../../guide/content'
import { useSession } from '../../session'

const settled = (r: ScheduleRow) => r.paidPrincipal === r.principal && r.paidInterest === r.interest && r.lateUnpaid === 0

function rowStatus(r: ScheduleRow, today: string, executed: boolean, live: boolean) {
  if (!executed) return <Tag>예상</Tag>
  if (settled(r)) return <Tag color="green">완납</Tag>
  if (!live) return <Tag>해지 정산</Tag>
  if (r.dueDate < today) return <Tag color="red">연체</Tag>
  return r.periodEnd <= today ? <Tag color="gold">청구</Tag> : <Tag>예정</Tag>
}

export default function ContractDetailPage() {
  const { id = '' } = useParams()
  const { label, reference } = useSession()
  const today = reference.businessDate
  const { data, error } = useQuery({ queryKey: ['contract', id], queryFn: () => api.get<ContractDetail>(`/contracts/${id}`) })
  if (error) return <Alert type="error" title={error.message} />
  if (!data) return <Spin />
  const { contract: c, vehicle, due, schedule } = data
  const lease = c.productType !== 'CORPORATE_LOAN'
  const work: StageKey[] = c.status === 'SIGNED' ? (lease ? ['order', 'execution'] : ['execution'])
    : due ? ['billing', ...(c.status === 'OVERDUE' ? ['overdue' as const] : []), ...(lease ? ['asset' as const] : []), 'closeout'] : []
  return (
    <>
      <PageTitle extra={<CodeTag group="CONTRACT_STATUS" code={c.status} />}>실행원장 · {c.customerName}</PageTitle>
      <StageGuide stage="ledger" />
      <Flex vertical gap={16}>
      <Card title={c.contractNo} extra={<Link to={`/applications/${c.applicationId}`}>신청·심사 내역</Link>}>
        <Descriptions size="small" bordered column={{ xs: 1, md: 3 }} items={[
          { key: 1, label: '고객', children: c.customerName },
          { key: 2, label: '상품', children: c.productName },
          { key: 3, label: '계좌', children: `${c.bankName} ${c.maskedAccountNo}` },
          { key: 4, label: lease ? '리스 이용금액' : '대출원금', children: <Won value={c.principal} /> },
          { key: 5, label: '금리·기간', children: `연 ${c.rate}% / ${c.termMonths}개월` },
          { key: 6, label: '실행일 ~ 만기일', children: c.startDate ? `${c.startDate} ~ ${c.endDate}` : '실행 전' },
          ...(lease ? [
            { key: 7, label: '취득원가', children: <Won value={c.acquisitionCost} /> },
            { key: 8, label: '선납금 / 보증금', children: <><Won value={c.prepayment} /> / <Won value={c.deposit} /></> },
            { key: 9, label: '잔존가치', children: <Won value={c.residualValue} /> },
          ] : [{ key: 7, label: '상환방식', children: label('REPAYMENT_METHOD', c.repaymentMethod) }]),
          ...(vehicle ? [
            { key: 10, label: '차량', children: vehicle.vehicleName },
            { key: 11, label: '등록번호', children: vehicle.plateNo ?? '등록 전' },
            { key: 12, label: '보험증권', children: vehicle.insurancePolicyNo ?? '확인 전' },
          ] : []),
        ]} />
      </Card>
      {work.length > 0 && (
        <nav className="work-links" aria-label="이 계약의 업무">
          {work.map((key) => <Link key={key} to={`/${key}/${id}`}>{stageOf(key).title}</Link>)}
        </nav>
      )}
      <Card>
        <Tabs items={[
          { key: 'journey', label: '진행 과정', children: <Journey id={id} lease={lease} /> },
          {
            key: 'schedule', label: lease ? '리스료 스케줄' : '상환 스케줄',
            children: (
              <Table size="small" rowKey="seq" dataSource={schedule} scroll={{ x: 'max-content' }} pagination={{ pageSize: 12, showSizeChanger: false }} columns={[
                { title: '회차', dataIndex: 'seq' }, { title: '납입일', dataIndex: 'dueDate' },
                { title: '원금', align: 'right', render: (_, r) => <Won value={r.principal} /> },
                { title: '이자', align: 'right', render: (_, r) => <Won value={r.interest} /> },
                { title: lease ? '월리스료' : '납입액', align: 'right', render: (_, r) => <Won value={r.principal + r.interest} /> },
                { title: '납입 후 잔액', align: 'right', render: (_, r) => <Won value={r.balance} /> },
                { title: '수납액', align: 'right', render: (_, r) => <Won value={r.paidPrincipal + r.paidInterest} /> },
                ...(c.productType === 'OPERATING_LEASE' ? [{ title: '감가상각비', align: 'right' as const, render: (_: unknown, r: ScheduleRow) => <Won value={r.depreciation} /> }] : []),
                { title: '상태', render: (_, r) => rowStatus(r, today, !!c.startDate, !!due) },
              ]} />
            ),
          },
          {
            key: 'receipts', label: '수납 내역',
            children: (
              <Table size="small" rowKey={(r) => `${r.receiptId}-${r.seq}-${r.kind}`} dataSource={data.receipts} scroll={{ x: 'max-content' }} columns={[
                { title: '수납일', dataIndex: 'receiptDate' }, { title: '방법', render: (_, r) => label('CHANNEL', r.channel) },
                { title: '수납금액', align: 'right', render: (_, r) => <Won value={r.amount} /> },
                { title: '회차', render: (_, r) => r.seq || '-' }, { title: '충당', render: (_, r) => label('ALLOCATION_KIND', r.kind) },
                { title: '충당금액', align: 'right', render: (_, r) => <Won value={r.allocatedAmount} /> },
              ]} />
            ),
          },
          { key: 'journals', label: '전표', children: <JournalTable contractId={c.contractId} /> },
          { key: 'history', label: '처리 이력', children: <HistoryTable group="CONTRACT_STATUS" rows={data.histories} /> },
        ]} />
      </Card>
    </Flex>
    </>
  )
}
