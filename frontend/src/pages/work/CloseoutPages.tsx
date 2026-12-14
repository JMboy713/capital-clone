import { Alert, Button, Card, Descriptions, Form, InputNumber, Modal, Radio, Tag } from 'antd'
import { useState } from 'react'
import { api } from '../../api/client'
import type { ContractDetail, Settlement } from '../../api/types'
import { MoneyInput, won, Won } from '../../components/common'
import { NextStep } from '../../components/StageGuide'
import { useAction, useSession } from '../../session'
import { ContractList, ContractWork, isLease, OperatorOnly, required, StagePage } from './common'

export function CloseoutListPage() {
  const { reference } = useSession()
  return (
    <StagePage stage="closeout">
      <ContractList stage="closeout" empty="이용 중인 계약이 없습니다" columns={[
        { title: '납부 원금', align: 'right', render: (_, r) => <Won value={r.paidPrincipal} /> }, { title: '만기일', dataIndex: 'endDate' },
        { title: '만기', render: (_, r) => (r.endDate! <= reference.businessDate ? <Tag color="gold">만기 도래</Tag> : '-') },
      ]} />
    </StagePage>
  )
}

export const CloseoutPage = () => <ContractWork stage="closeout">{(data, id) => <Closeout data={data} id={id} />}</ContractWork>

function Closeout({ data, id }: { data: ContractDetail; id: string }) {
  const { can, reference } = useSession()
  const c = data.contract
  const lease = isLease(c)
  if (!data.due) {
    return (
      <Card title={c.status === 'SIGNED' ? '실행 전 계약' : '종결된 계약'}>
        <p style={{ margin: 0 }}>{c.status === 'TERMINATED' ? '만기 전에 정산하고 끝냈습니다.' : c.status === 'MATURED' ? '만기까지 이용하고 끝냈습니다.' : '아직 실행하지 않은 계약입니다.'}</p>
        {lease && c.status !== 'SIGNED' && <NextStep stage="disposal">반납받은 차량이 있으면 팝니다. 다음 업무:</NextStep>}
      </Card>
    )
  }
  const allPaid = data.schedule.every((r) => r.paidPrincipal === r.principal && r.paidInterest === r.interest && r.lateUnpaid === 0)
  if (!can('OPERATIONS')) return <OperatorOnly />
  if (!(lease && allPaid)) {
    return (
      <Card title={lease ? '중도해지' : '중도상환'}>
        <p style={{ marginTop: 0 }}>{lease ? '남은 원금과 잔존가치에서 보증금, 돌려받는 차량의 평가액을 빼고 정산합니다.' : '남은 원금, 지난 날짜만큼의 이자, 수수료를 한 번에 받고 끝냅니다.'} 만기일은 {c.endDate}입니다.</p>
        <Termination id={id} lease={lease} />
      </Card>
    )
  }
  if (c.status === 'ACTIVE' && c.endDate! <= reference.businessDate) return <Maturity id={id} residual={c.residualValue} />
  return <Alert type="info" title={`모든 회차를 받았습니다. 만기일(${c.endDate})부터 반납, 인수, 재리스를 처리할 수 있습니다.`} />
}

function Termination({ id, lease }: { id: string; lease: boolean }) {
  const [quote, setQuote] = useState<Settlement>()
  const load = useAction(() => api.get<Settlement>(`/contracts/${id}/termination`), '정산금을 조회했습니다', setQuote)
  const terminate = useAction(() => api.post(`/contracts/${id}/termination`, { expectedTotal: quote!.total }), '중도해지했습니다', () => setQuote(undefined))
  const items: [string, number][] = quote ? [
    [lease ? '미회수 원금(잔존가치 포함)' : '미도래 원금', quote.unduePrincipal], ['미납금(비용·연체이자 포함)', quote.due.total],
    ['경과이자', quote.accruedInterest], ['해지수수료', quote.fee],
    ...(lease ? [['보증금 차감', -quote.deposit], ['반납차량 평가액 차감', -quote.vehicleValue]] as [string, number][] : []),
  ] : []
  return (
    <>
      <Button danger loading={load.isPending} onClick={() => load.mutate(undefined)}>{lease ? '해지 정산금 조회' : '상환금 조회'}</Button>
      <Modal title={lease ? '중도해지 정산' : '중도상환 정산'} open={!!quote} onCancel={() => setQuote(undefined)} okText="정산하고 종결" okButtonProps={{ danger: true }}
        confirmLoading={terminate.isPending} onOk={() => terminate.mutate(undefined)}>
        {quote && (
          <Descriptions size="small" bordered column={1} items={[
            ...items.map(([label, value]) => ({ key: label, label, children: <Won value={value} /> })),
            { key: 'total', label: quote.total >= 0 ? '고객이 낼 금액' : '고객에게 돌려줄 금액', children: <strong>{won(Math.abs(quote.total))}</strong> },
          ]} />
        )}
      </Modal>
    </>
  )
}

function Maturity({ id, residual }: { id: string; residual: number }) {
  const { options } = useSession()
  const [form] = Form.useForm()
  const extending = Form.useWatch('option', form) === 'EXTEND'
  const mature = useAction((v: object) => api.post(`/contracts/${id}/maturity`, v), '만기 처리했습니다')
  return (
    <Card title={`만기 처리 (잔존가치 ${won(residual)})`}>
      <Form form={form} layout="vertical" onFinish={mature.mutate} initialValues={{ option: 'RETURN' }} style={{ maxWidth: 480 }}>
        <Form.Item name="option" label="방법" extra="반납은 차량을 돌려주고, 인수는 잔존가치를 내고 소유하며, 재리스는 잔존가치를 원금으로 다시 이용합니다.">
          <Radio.Group options={options('MATURITY_OPTION')} />
        </Form.Item>
        {extending && (
          <>
            <Form.Item name="extendMonths" label="연장 기간(개월)" rules={required}><InputNumber min={6} max={36} precision={0} /></Form.Item>
            <Form.Item name="newResidual" label="새 잔존가치" rules={required}><MoneyInput /></Form.Item>
          </>
        )}
        <Button type="primary" htmlType="submit" loading={mature.isPending}>만기 처리</Button>
      </Form>
    </Card>
  )
}
