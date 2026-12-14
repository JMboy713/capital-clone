import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, DatePicker, Descriptions, Form, Input, Popconfirm, Spin, Steps } from 'antd'
import dayjs, { type Dayjs } from 'dayjs'
import { Link } from 'react-router'
import { api } from '../../api/client'
import type { ContractDetail } from '../../api/types'
import type { PurchaseOrder } from '../../api/work'
import { MoneyInput, won, Won } from '../../components/common'
import { NextStep } from '../../components/StageGuide'
import { useAction, useSession } from '../../session'
import { ContractList, ContractWork, isLease, OperatorOnly, required, StagePage } from './common'

const useOrder = (id: string, enabled = true) => useQuery({
  queryKey: ['order', id], enabled, queryFn: async () => (await api.get<PurchaseOrder | undefined>(`/assets/${id}/order`)) ?? null,
})

export const OrderListPage = () => (
  <StagePage stage="order">
    <ContractList stage="order" empty="발주하거나 검수할 차량이 없습니다" columns={[{ title: '취득원가', align: 'right', render: (_, r) => <Won value={r.acquisitionCost} /> }, { title: '계약일', dataIndex: 'contractDate' }]} />
  </StagePage>
)

export const OrderPage = () => <ContractWork stage="order">{(data, id) => <Order data={data} id={id} />}</ContractWork>

function Order({ data, id }: { data: ContractDetail; id: string }) {
  const { can, reference } = useSession()
  const { data: order, isPending } = useOrder(id)
  const today = dayjs(reference.businessDate)
  const place = useAction((v: { expectedDate: Dayjs; advanceAmount: number }) => api.post(`/assets/${id}/order`, { ...v, expectedDate: v.expectedDate.format('YYYY-MM-DD') }), '발주했습니다')
  const inspect = useAction((v: object) => api.post(`/assets/${id}/inspection`, v), '인수 검수를 마쳤습니다')
  if (!isLease(data.contract)) return <Alert type="info" title="대출은 차량이 없으므로 발주하지 않고 바로 실행합니다." />
  if (isPending) return <Spin />
  const delivered = !!order?.deliveredDate
  return (
    <>
      <Steps size="small" current={delivered ? 3 : order ? 1 : 0} items={[{ title: '발주·선급' }, { title: '차량 인수 검수' }, { title: '리스 실행' }]} />
      {order && (
        <Card title="발주 내역">
          <Descriptions size="small" column={{ xs: 1, md: 3 }} items={[
            { key: 1, label: '발주번호', children: order.orderNo }, { key: 2, label: '발주일', children: order.orderDate }, { key: 3, label: '인도예정일', children: order.expectedDate },
            { key: 4, label: '선급금', children: <Won value={order.advanceAmount} /> }, { key: 5, label: '실행 때 줄 잔금', children: <Won value={data.contract.acquisitionCost - order.advanceAmount} /> },
            { key: 6, label: '인수 검수', children: delivered ? `${order.deliveredDate} ${order.inspectionNote}` : '차량을 기다리는 중' },
          ]} />
          {delivered && data.contract.status === 'SIGNED' && <NextStep stage="execution" to={`/execution/${id}`}>검수를 마쳤습니다. 다음 업무:</NextStep>}
        </Card>
      )}
      {!can('OPERATIONS') ? !delivered && <OperatorOnly /> : !order ? (
        <Card key="order" title="차량 발주">
          <Form layout="vertical" style={{ maxWidth: 480 }} onFinish={place.mutate} initialValues={{ expectedDate: today, advanceAmount: 5000000 }}>
            <Form.Item name="expectedDate" label="인도예정일" rules={required}><DatePicker minDate={today} style={{ width: '100%' }} /></Form.Item>
            <Form.Item name="advanceAmount" label="판매사에 먼저 줄 계약금" rules={required} extra="차를 받기 전에 낸 돈이라 비용이 아니라 선급자산으로 적습니다. 없으면 0원으로 두세요."><MoneyInput /></Form.Item>
            <Button type="primary" htmlType="submit" loading={place.isPending}>발주</Button>
          </Form>
        </Card>
      ) : !delivered && (
        <Card key="inspect" title="차량 인수 검수">
          <Form layout="vertical" style={{ maxWidth: 480 }} onFinish={inspect.mutate} initialValues={{ note: '주문 사양과 일치, 외관 이상 없음' }}>
            <Form.Item name="note" label="검수 결과" rules={required}><Input.TextArea maxLength={500} rows={2} /></Form.Item>
            <Button type="primary" htmlType="submit" loading={inspect.isPending}>검수 완료</Button>
          </Form>
        </Card>
      )}
    </>
  )
}

export const ExecutionListPage = () => (
  <StagePage stage="execution">
    <ContractList stage="execution" empty="실행을 기다리는 계약이 없습니다" columns={[{ title: '금리', align: 'right', render: (_, r) => `${r.rate}%` }, { title: '계약일', dataIndex: 'contractDate' }]} />
  </StagePage>
)

export const ExecutionPage = () => <ContractWork stage="execution">{(data, id) => <Execution data={data} id={id} />}</ContractWork>

function Execution({ data, id }: { data: ContractDetail; id: string }) {
  const { can } = useSession()
  const c = data.contract
  const lease = isLease(c)
  const { data: order, isLoading } = useOrder(id, lease)
  const execute = useAction(() => api.post(`/contracts/${id}/execution`), '실행했습니다')
  if (c.status !== 'SIGNED') {
    return (
      <Card title="실행 완료">
        <p style={{ margin: 0 }}>{c.startDate}에 {lease ? '판매사에 잔금을 주고 차량을 등록해 리스를 시작했습니다.' : '대출금을 고객 계좌로 지급했습니다.'}</p>
        {lease && data.vehicle && <p>차량번호 {data.vehicle.plateNo}, 보험증권 {data.vehicle.insurancePolicyNo}</p>}
        <NextStep stage="ledger" to={`/contracts/${id}`}>회차표가 확정되었습니다. 다음 업무:</NextStep>
      </Card>
    )
  }
  if (isLoading) return <Spin />
  if (lease && !order?.deliveredDate) return <Alert type="warning" showIcon title="차량 발주와 인수 검수를 먼저 마쳐야 합니다." action={<Link to={`/order/${id}`}>발주 화면으로</Link>} />
  const amount = lease ? c.acquisitionCost - order!.advanceAmount : c.principal
  return (
    <Card title="지급 내용">
      <Descriptions size="small" bordered column={1} style={{ maxWidth: 560 }} items={[
        { key: 1, label: '받는 곳', children: lease ? data.vehicle?.dealerName : `${c.customerName} (${c.bankName} ${c.maskedAccountNo})` },
        ...(lease ? [{ key: 2, label: '취득원가', children: <Won value={c.acquisitionCost} /> }, { key: 3, label: '이미 낸 선급금', children: <Won value={-order!.advanceAmount} /> }] : []),
        { key: 4, label: '오늘 지급할 금액', children: <strong><Won value={amount} /></strong> },
        ...(lease ? [{ key: 5, label: '고객에게 받을 돈', children: <>선납금 <Won value={c.prepayment} />, 보증금 <Won value={c.deposit} /></> }] : []),
      ]} />
      <p>{lease ? '계좌와 자동차보험을 확인한 뒤 잔금을 지급하고, 회사 이름으로 차량을 등록합니다.' : '계좌 명의를 확인한 뒤 대출금을 지급합니다.'}</p>
      {!can('OPERATIONS') ? <OperatorOnly /> : (
        <Popconfirm title={`${won(amount)}을 지급하고 실행할까요?`} onConfirm={() => execute.mutate(undefined)}>
          <Button type="primary" loading={execute.isPending}>{lease ? '리스 실행' : '대출 실행'}</Button>
        </Popconfirm>
      )}
    </Card>
  )
}
