import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, DatePicker, Descriptions, Flex, Form, Input, InputNumber, Modal, Select, Table, Tabs, Tag } from 'antd'
import dayjs, { type Dayjs } from 'dayjs'
import { useState } from 'react'
import { Link } from 'react-router'
import { api } from '../../api/client'
import type { ContractDetail, Due } from '../../api/types'
import type { Bill, Note, OverdueItem } from '../../api/work'
import { MoneyInput, won, Won } from '../../components/common'
import { useAction, useSession } from '../../session'
import { ContractList, ContractWork, OperatorOnly, required, StagePage } from './common'

function DueView({ due }: { due: Due }) {
  return (
    <Descriptions size="small" bordered column={{ xs: 1, md: 5 }} items={[
      { key: 1, label: '비용', children: <Won value={due.cost} /> }, { key: 2, label: '연체이자', children: <Won value={due.late} /> },
      { key: 3, label: '이자', children: <Won value={due.interest} /> }, { key: 4, label: '원금', children: <Won value={due.principal} /> },
      { key: 5, label: '합계', children: <strong><Won value={due.total} /></strong> },
    ]} />
  )
}

function BillPaper({ bill: b, tax }: { bill: Bill; tax: boolean }) {
  return (
    <div className="paper">
      <h2>{tax ? '계산서' : '청구서'}</h2>
      <p>{b.customerName} 귀하<br />{tax ? `계산서번호 ${b.taxDocumentNo}` : `청구번호 ${b.billNo}`} · 발행일 {b.issuedDate}<br />계약번호 {b.contractNo} · {b.productName} {b.seq}회차</p>
      <table><tbody>
        {tax ? <><tr><th>공급가액 (리스료)</th><td>{won(b.principal + b.interest)}</td></tr><tr><th>부가가치세</th><td>면세</td></tr></>
          : <><tr><th>원금</th><td>{won(b.principal)}</td></tr><tr><th>이자</th><td>{won(b.interest)}</td></tr><tr><th>납입일</th><td>{b.dueDate}</td></tr></>}
        <tr className="sum"><th>합계</th><td>{won(b.principal + b.interest)}</td></tr>
      </tbody></table>
      <p>학습용 가상 문서이며 법적 효력이 없습니다.</p>
    </div>
  )
}

function BillTable({ contractId }: { contractId?: string }) {
  const [paper, setPaper] = useState<{ bill: Bill; tax: boolean }>()
  const { data, isLoading } = useQuery({ queryKey: ['bills', contractId], queryFn: () => api.get<Bill[]>(`/work/bills${contractId ? `?contractId=${contractId}` : ''}`) })
  return (
    <>
      <Table size="small" rowKey="billId" loading={isLoading} dataSource={data} scroll={{ x: 'max-content' }} locale={{ emptyText: '발행한 청구서가 없습니다' }} columns={[
        { title: '청구번호', dataIndex: 'billNo' }, { title: '발행일', dataIndex: 'issuedDate' },
        ...(contractId ? [] : [{ title: '계약', render: (_: unknown, r: Bill) => <Link to={`/billing/${r.contractId}`}>{r.contractNo}</Link> }, { title: '고객', dataIndex: 'customerName' }]),
        { title: '회차', dataIndex: 'seq' }, { title: '납입일', dataIndex: 'dueDate' }, { title: '청구액', align: 'right', render: (_, r) => <Won value={r.principal + r.interest} /> },
        { title: '수납', render: (_, r) => <Tag color={r.settled ? 'green' : 'default'}>{r.settled ? '완납' : '미납'}</Tag> },
        {
          title: '문서', render: (_, r) => (
            <Flex gap={8}>
              <Button type="link" size="small" onClick={() => setPaper({ bill: r, tax: false })}>청구서</Button>
              {r.taxDocumentNo && <Button type="link" size="small" onClick={() => setPaper({ bill: r, tax: true })}>계산서</Button>}
            </Flex>
          ),
        },
      ]} />
      <Modal open={!!paper} onCancel={() => setPaper(undefined)} okText="인쇄" cancelText="닫기" onOk={() => window.print()}>{paper && <BillPaper {...paper} />}</Modal>
    </>
  )
}

export function BillingListPage() {
  const { can } = useSession()
  const [days, setDays] = useState(31)
  const issue = useAction(() => api.post<{ count: number }>('/work/bills', { days }), '청구서를 발행했습니다')
  return (
    <StagePage stage="billing" extra={<Link to="/closing">일마감으로 기준일 넘기기</Link>}>
      <Tabs items={[
        {
          key: 'due', label: '입금 처리할 계약',
          children: <ContractList stage="billing" empty="지금 받을 돈이 있는 계약이 없습니다. 납입일이 되면 여기에 나타납니다." columns={[{ title: '만기일', dataIndex: 'endDate' }]} />,
        },
        {
          key: 'bills', label: '청구서·계산서',
          children: (
            <>
              {can('OPERATIONS') && (
                <Flex gap={8} align="center" wrap style={{ marginBottom: 16 }}>
                  앞으로 <InputNumber aria-label="발행 기간" min={0} max={62} precision={0} value={days} onChange={(v) => setDays(v ?? 0)} style={{ width: 80 }} /> 일 안에 납입일이 오는 회차
                  <Button type="primary" loading={issue.isPending} onClick={() => issue.mutate(undefined)}>청구서 발행</Button>
                </Flex>
              )}
              <BillTable />
            </>
          ),
        },
      ]} />
    </StagePage>
  )
}

export const BillingPage = () => <ContractWork stage="billing">{(data, id) => <Receive data={data} id={id} />}</ContractWork>

function ReceiptForm({ id, due }: { id: string; due: Due }) {
  const [form] = Form.useForm()
  // 응답을 못 받고 다시 눌러도 같은 입금으로 처리되도록, 성공할 때까지 같은 키를 쓴다.
  const [requestKey, setRequestKey] = useState(() => crypto.randomUUID())
  const receive = useAction((v: { amount: number }) => api.post(`/contracts/${id}/receipts`, { ...v, requestKey }), '수납했습니다', () => {
    setRequestKey(crypto.randomUUID())
    form.resetFields()
  })
  return (
    <Form form={form} layout="vertical" onFinish={receive.mutate} style={{ maxWidth: 320 }}>
      <Form.Item name="amount" label="입금액" rules={required} extra="비용 → 연체이자 → 이자 → 원금 순으로 채웁니다."><MoneyInput min={1} /></Form.Item>
      <Flex gap={8}>
        <Button onClick={() => form.setFieldValue('amount', due.total)} disabled={!due.total}>청구액 전액</Button>
        <Button type="primary" htmlType="submit" loading={receive.isPending} disabled={!due.total}>입금 처리</Button>
      </Flex>
    </Form>
  )
}

function Receive({ data, id }: { data: ContractDetail; id: string }) {
  const { can, reference, label } = useSession()
  const { due } = data
  return (
    <>
      <Card title={`지금 받을 돈 (${reference.businessDate} 기준)`}>
        {!due ? '이용 중인 계약이 아닙니다.' : (
          <Flex vertical gap={16}>
            <DueView due={due} />
            {!due.total ? <span>아직 납입일이 오지 않았습니다. <Link to="/closing">일마감</Link>으로 기준일을 넘기면 청구액이 생깁니다.</span> : can('OPERATIONS') ? <ReceiptForm id={id} due={due} /> : <OperatorOnly />}
          </Flex>
        )}
      </Card>
      <Card title="청구서·계산서"><BillTable contractId={id} /></Card>
      <Card title="입금 내역">
        <Table size="small" rowKey={(r) => `${r.receiptId}-${r.seq}-${r.kind}`} dataSource={data.receipts} scroll={{ x: 'max-content' }} locale={{ emptyText: '입금 내역이 없습니다' }} columns={[
          { title: '입금일', dataIndex: 'receiptDate' }, { title: '방법', render: (_, r) => label('CHANNEL', r.channel) }, { title: '입금액', align: 'right', render: (_, r) => <Won value={r.amount} /> },
          { title: '회차', render: (_, r) => r.seq || '-' }, { title: '채운 곳', render: (_, r) => label('ALLOCATION_KIND', r.kind) }, { title: '채운 금액', align: 'right', render: (_, r) => <Won value={r.allocatedAmount} /> },
        ]} />
      </Card>
    </>
  )
}

export function OverdueListPage() {
  const { data, isLoading } = useQuery({ queryKey: ['overdues'], queryFn: () => api.get<OverdueItem[]>('/work/overdues') })
  return (
    <StagePage stage="overdue">
      <Table rowKey="contractId" loading={isLoading} dataSource={data} scroll={{ x: 'max-content' }} locale={{ emptyText: '연체 중인 계약이 없습니다' }} columns={[
        { title: '계약번호', render: (_, r) => <Link to={`/overdue/${r.contractId}`}>{r.contractNo}</Link> }, { title: '고객', dataIndex: 'customerName' }, { title: '상품', dataIndex: 'productName' },
        { title: '납입일', dataIndex: 'startDate' }, { title: '연체일수', align: 'right', render: (_, r) => <strong>{r.days}일</strong> },
        { title: '연체이율', align: 'right', render: (_, r) => `${r.lateRate}%` }, { title: '연체이자', align: 'right', render: (_, r) => <Won value={r.due.late} /> },
        { title: '받을 돈', align: 'right', render: (_, r) => <Won value={r.due.total} /> }, { title: '최근 독촉', render: (_, r) => r.lastNoteDate ?? '없음' },
      ]} />
    </StagePage>
  )
}

export const OverduePage = () => <ContractWork stage="overdue">{(data, id) => <Overdue data={data} id={id} />}</ContractWork>

function Overdue({ data, id }: { data: ContractDetail; id: string }) {
  const { can, options, label, reference } = useSession()
  const [form] = Form.useForm()
  const { data: notes } = useQuery({ queryKey: ['notes', id], queryFn: () => api.get<Note[]>(`/work/contracts/${id}/notes`) })
  const add = useAction((v: { promisedDate?: Dayjs }) => api.post(`/work/contracts/${id}/notes`, { ...v, promisedDate: v.promisedDate?.format('YYYY-MM-DD') }), '독촉을 기록했습니다', () => form.resetFields())
  const addCost = useAction((v: object) => api.post(`/contracts/${id}/costs`, v), '비용을 청구액에 더했습니다')
  const overdue = data.contract.status === 'OVERDUE'
  return (
    <>
      {!overdue && <Alert type="success" title="지금은 연체 상태가 아닙니다." />}
      {data.due && <Card title="밀린 금액" extra={<Link to={`/billing/${id}`}>입금 처리</Link>}><DueView due={data.due} /></Card>}
      {overdue && (can('OPERATIONS') ? (
        <Card title="독촉">
          <Flex wrap gap={40}>
            <Form form={form} layout="vertical" onFinish={add.mutate} style={{ flex: '1 1 320px', maxWidth: 480 }} initialValues={{ method: 'PHONE' }}>
              <Form.Item name="method" label="연락 방법"><Select options={options('COLLECTION_METHOD')} /></Form.Item>
              <Form.Item name="content" label="통화·안내 내용" rules={required}><Input.TextArea maxLength={1000} rows={3} /></Form.Item>
              <Form.Item name="promisedDate" label="납부 약속일"><DatePicker minDate={dayjs(reference.businessDate)} style={{ width: '100%' }} /></Form.Item>
              <Button type="primary" htmlType="submit" loading={add.isPending}>독촉 기록</Button>
            </Form>
            <Form layout="vertical" onFinish={addCost.mutate} style={{ flex: '1 1 240px', maxWidth: 320 }} initialValues={{ description: '내용증명 발송비' }}>
              <Form.Item name="amount" label="회수비용" rules={required} extra="회사가 먼저 내고 고객에게 청구합니다."><MoneyInput min={1} step={10000} /></Form.Item>
              <Form.Item name="description" label="내용" rules={required}><Input maxLength={100} /></Form.Item>
              <Button htmlType="submit" loading={addCost.isPending}>비용 등록</Button>
            </Form>
          </Flex>
        </Card>
      ) : <OperatorOnly />)}
      <Card title="독촉 기록">
        <Table size="small" rowKey="noteId" dataSource={notes} pagination={false} scroll={{ x: 'max-content' }} locale={{ emptyText: '기록이 없습니다' }} columns={[
          { title: '일자', dataIndex: 'noteDate' }, { title: '방법', render: (_, r) => label('COLLECTION_METHOD', r.method) }, { title: '내용', dataIndex: 'content', className: 'prewrap' },
          { title: '납부 약속일', render: (_, r) => r.promisedDate ?? '-' }, { title: '담당', dataIndex: 'createdBy' },
        ]} />
      </Card>
    </>
  )
}
