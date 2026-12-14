import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, Form, Input, Modal, Radio, Table, Tabs, type TableColumnsType } from 'antd'
import { useState } from 'react'
import { Link } from 'react-router'
import { api } from '../../api/client'
import type { ContractDetail } from '../../api/types'
import type { Accrual, Depreciation, Expense, ReturnedVehicle } from '../../api/work'
import { MoneyInput, won, Won } from '../../components/common'
import { useAction, useSession } from '../../session'
import { ContractList, ContractWork, isLease, OperatorOnly, required, StagePage } from './common'

const KIND: Record<string, { payee: string; bearer: 'COMPANY' | 'CUSTOMER'; text: string; help: string }> = {
  COMMISSION: { payee: '가상모터스', bearer: 'COMPANY', text: '영업수수료', help: '고객을 소개한 판매사나 에이전시에 줍니다. 회사의 영업비용이라 고객에게 청구하지 않습니다.' },
  MAINTENANCE: { payee: '가상정비센터', bearer: 'COMPANY', text: '정기점검', help: '정비 포함 상품이면 회사가, 이용자 과실이면 고객이 부담합니다.' },
  INSURANCE: { payee: '가상손해보험', bearer: 'CUSTOMER', text: '자동차보험료', help: '보통 이용자가 보험에 듭니다. 회사가 대신 냈으면 고객에게 청구합니다.' },
  TAX: { payee: '가상시청', bearer: 'CUSTOMER', text: '자동차세', help: '차주가 회사라 고지서가 회사로 옵니다. 월리스료에 들어 있지 않으면 고객에게 청구합니다.' },
  FINE: { payee: '가상경찰서', bearer: 'CUSTOMER', text: '속도위반 범칙금', help: '고지서는 차주인 회사로 오지만 운전한 고객이 부담합니다.' },
}

function ExpenseTable({ contractId, kind }: { contractId?: string; kind?: string }) {
  const { label } = useSession()
  const { data, isLoading } = useQuery({ queryKey: ['expenses', contractId], queryFn: () => api.get<Expense[]>(`/assets/expenses${contractId ? `?contractId=${contractId}` : ''}`) })
  const columns: TableColumnsType<Expense> = [
    { title: '일자', dataIndex: 'expenseDate' }, { title: '종류', render: (_, r) => label('EXPENSE_KIND', r.kind) },
    { title: '내용', dataIndex: 'description' }, { title: '받는 곳', dataIndex: 'payee' },
    { title: '금액', align: 'right', render: (_, r) => <Won value={r.amount} /> }, { title: '부담', render: (_, r) => label('BEARER', r.bearer) },
  ]
  if (!contractId) columns.splice(1, 0, { title: '차량', render: (_, r) => <Link to={`/asset/${r.contractId}`}>{r.vehicleName} ({r.contractNo})</Link> })
  return <Table size="small" rowKey="expenseId" loading={isLoading} dataSource={data?.filter((e) => !kind || e.kind === kind)} scroll={{ x: 'max-content' }} locale={{ emptyText: '등록한 비용이 없습니다' }} columns={columns} />
}

export function AssetListPage() {
  const { options } = useSession()
  return (
    <StagePage stage="asset">
      <Tabs items={[
        { key: 'vehicles', label: '보유 차량', children: <ContractList stage="asset" empty="운행 중인 리스 차량이 없습니다" columns={[{ title: '취득원가', align: 'right', render: (_, r) => <Won value={r.acquisitionCost} /> }, { title: '만기일', dataIndex: 'endDate' }]} /> },
        ...options('EXPENSE_KIND').map((o) => ({ key: o.value, label: o.label, children: <><p className="flow-intro">{KIND[o.value].help} 비용은 보유 차량을 눌러 등록합니다.</p><ExpenseTable kind={o.value} /></> })),
      ]} />
    </StagePage>
  )
}

export const AssetPage = () => <ContractWork stage="asset">{(data, id) => <Asset data={data} id={id} />}</ContractWork>

function Asset({ data, id }: { data: ContractDetail; id: string }) {
  const { can, options } = useSession()
  const [form] = Form.useForm()
  const [requestKey, setRequestKey] = useState(() => crypto.randomUUID())
  const kind = (Form.useWatch('kind', form) as string | undefined) ?? 'MAINTENANCE'
  const fill = (k: string) => form.setFieldsValue({ payee: k === 'COMMISSION' ? data.vehicle?.dealerName : KIND[k].payee, bearer: KIND[k].bearer, description: KIND[k].text })
  const add = useAction((v: object) => api.post(`/assets/${id}/expenses`, { ...v, requestKey }), '비용을 지급하고 등록했습니다', () => {
    setRequestKey(crypto.randomUUID())
    form.resetFields()
  })
  if (!isLease(data.contract)) return <Alert type="info" title="대출에는 관리할 차량이 없습니다." />
  return (
    <>
      {data.due && (can('OPERATIONS') ? (
        <Card title="비용 등록">
          <Form form={form} layout="vertical" style={{ maxWidth: 560 }} onFinish={add.mutate}
            initialValues={{ kind: 'MAINTENANCE', bearer: KIND.MAINTENANCE.bearer, payee: KIND.MAINTENANCE.payee, description: KIND.MAINTENANCE.text }}>
            <Form.Item name="kind" label="종류" extra={KIND[kind].help}><Radio.Group options={options('EXPENSE_KIND')} onChange={(e) => fill(e.target.value)} /></Form.Item>
            <Form.Item name="payee" label="받는 곳" rules={required}><Input maxLength={100} /></Form.Item>
            <Form.Item name="amount" label="금액" rules={required} extra={kind === 'COMMISSION' ? `이용금액의 1%면 ${won(Math.floor(data.contract.principal / 100))}입니다. (가정)` : undefined}><MoneyInput min={1} step={10000} /></Form.Item>
            <Form.Item name="bearer" label="누가 부담하나요" extra="회사면 비용으로 끝나고, 고객이면 회사가 먼저 낸 뒤 다음 입금 때 받습니다.">
              <Radio.Group options={options('BEARER')} disabled={kind === 'COMMISSION'} />
            </Form.Item>
            <Form.Item name="description" label="내용" rules={required}><Input maxLength={200} /></Form.Item>
            <Button type="primary" htmlType="submit" loading={add.isPending}>지급하고 등록</Button>
          </Form>
        </Card>
      ) : <OperatorOnly />)}
      <Card title="이 차량에 쓴 비용"><ExpenseTable contractId={id} /></Card>
    </>
  )
}

export function DisposalPage() {
  const { can, reference } = useSession()
  const [target, setTarget] = useState<ReturnedVehicle>()
  const [form] = Form.useForm()
  const price = Form.useWatch('salePrice', form) as number | undefined
  const { data: returned, isLoading } = useQuery({ queryKey: ['returned'], queryFn: () => api.get<ReturnedVehicle[]>('/assets/returned') })
  const { data: depreciations } = useQuery({ queryKey: ['depreciations'], queryFn: () => api.get<Depreciation[]>('/assets/depreciations') })
  const sell = useAction((v: object) => api.post(`/assets/${target!.contractId}/disposal`, v), '매각했습니다', () => { setTarget(undefined); form.resetFields() })
  const gain = (value: number) => (value >= 0 ? `처분이익 ${won(value)}` : `처분손실 ${won(-value)}`)
  return (
    <StagePage stage="disposal">
      <h2 className="section-title">반납 차량</h2>
      <Table rowKey="contractId" loading={isLoading} dataSource={returned} scroll={{ x: 'max-content' }} locale={{ emptyText: '반납받은 차량이 없습니다' }} columns={[
        { title: '차량', render: (_, r) => `${r.vehicleName} ${r.plateNo ?? ''}` }, { title: '계약', render: (_, r) => <Link to={`/contracts/${r.contractId}`}>{r.contractNo}</Link> },
        { title: '장부금액', align: 'right', render: (_, r) => <Won value={r.bookValue} /> }, { title: '매각일', render: (_, r) => r.disposalDate ?? '보유 중' },
        { title: '산 곳', render: (_, r) => r.buyer ?? '-' }, { title: '매각금액', align: 'right', render: (_, r) => <Won value={r.salePrice} /> }, { title: '손익', render: (_, r) => (r.salePrice == null ? '-' : gain(r.salePrice - r.bookValue)) },
        { title: '처리', render: (_, r) => r.salePrice == null && can('OPERATIONS') && <Button size="small" onClick={() => setTarget(r)}>매각</Button> },
      ]} />
      <h2 className="section-title">운용리스 감가상각 ({reference.businessDate} 기준)</h2>
      <p className="flow-intro">취득원가에서 잔존가치를 뺀 금액을 기간으로 나눠 매달 비용으로 적습니다. 일마감이 응당일마다 자동으로 처리합니다.</p>
      <Table rowKey="contractId" dataSource={depreciations} scroll={{ x: 'max-content' }} locale={{ emptyText: '이용 중인 운용리스가 없습니다' }} columns={[
        { title: '차량', dataIndex: 'vehicleName' }, { title: '계약', render: (_, r) => <Link to={`/contracts/${r.contractId}`}>{r.contractNo}</Link> },
        { title: '취득원가', align: 'right', render: (_, r) => <Won value={r.cost} /> }, { title: '감가상각누계', align: 'right', render: (_, r) => <Won value={r.accumulated} /> },
        { title: '장부금액', align: 'right', render: (_, r) => <strong><Won value={r.bookValue} /></strong> }, { title: '잔존가치', align: 'right', render: (_, r) => <Won value={r.residualValue} /> },
      ]} />
      <Modal title={`${target?.vehicleName} 매각`} open={!!target} onCancel={() => setTarget(undefined)} okText="매각" cancelText="취소" confirmLoading={sell.isPending} onOk={form.submit}>
        <p>장부금액은 {won(target?.bookValue)}입니다. 이보다 비싸게 팔면 이익, 싸게 팔면 손실입니다.</p>
        <Form form={form} layout="vertical" onFinish={sell.mutate} initialValues={{ buyer: '가상중고차매매' }}>
          <Form.Item name="buyer" label="산 곳" rules={required}><Input maxLength={100} /></Form.Item>
          <Form.Item name="salePrice" label="매각금액" rules={required} extra={price && target ? gain(price - target.bookValue) : undefined}><MoneyInput min={1} /></Form.Item>
        </Form>
      </Modal>
    </StagePage>
  )
}

export function AccrualPage() {
  const { can, reference } = useSession()
  const { data, isLoading } = useQuery({ queryKey: ['accruals'], queryFn: () => api.get<Accrual[]>('/work/accruals') })
  const run = useAction(() => api.post('/work/accruals'), '미수수익을 인식했습니다')
  return (
    <StagePage stage="accrual">
      <Card title={`${reference.businessDate} 결산`} style={{ marginBottom: 16 }}>
        <p style={{ marginTop: 0 }}>마지막 납입일부터 오늘까지 벌었지만 아직 청구하지 않은 이자와 리스료를 계산해 전표를 만듭니다. 연체 계약은 제외하며, 다음 일마감 때 자동으로 되돌립니다.</p>
        {can('OPERATIONS') ? <Button type="primary" loading={run.isPending} onClick={() => run.mutate(undefined)}>오늘 날짜로 수익보정</Button> : <OperatorOnly />}
      </Card>
      <Table rowKey={(r) => `${r.contractId}-${r.accrualDate}`} loading={isLoading} dataSource={data} scroll={{ x: 'max-content' }} locale={{ emptyText: '수익보정 내역이 없습니다' }} columns={[
        { title: '결산일', dataIndex: 'accrualDate' }, { title: '계약', render: (_, r) => <Link to={`/contracts/${r.contractId}`}>{r.contractNo}</Link> }, { title: '고객', dataIndex: 'customerName' },
        { title: '상품', dataIndex: 'productName' }, { title: '경과일수', align: 'right', render: (_, r) => `${r.elapsedDays}일` }, { title: '미수수익', align: 'right', render: (_, r) => <Won value={r.amount} /> },
        { title: '되돌린 날', render: (_, r) => r.reversedDate ?? '되돌리기 전' },
      ]} />
    </StagePage>
  )
}
