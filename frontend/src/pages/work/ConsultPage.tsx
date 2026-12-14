import { useQuery } from '@tanstack/react-query'
import { Button, Card, Col, Flex, Form, Input, InputNumber, Modal, Radio, Row, Select, Table, Tabs, Typography } from 'antd'
import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api } from '../../api/client'
import type { Application, LeaseQuote } from '../../api/types'
import type { ConditionCell, Consultation } from '../../api/work'
import { MoneyInput, won, Won } from '../../components/common'
import CustomerSelect from '../../components/CustomerSelect'
import LeaseTermsView from '../../components/LeaseTermsView'
import { useAction, useSession } from '../../session'
import { required, StagePage } from './common'

interface LeaseInput { productCode: string; termMonths: number; vehiclePrice: number; optionPrice: number; discount: number; residualValue: number }
interface LoanResult { rate: number; firstPayment: number; lastPayment: number; totalInterest: number }

const MONEY = [['vehiclePrice', '차량가격'], ['optionPrice', '옵션가격'], ['discount', '할인액'], ['prepayment', '선납금'], ['deposit', '보증금'], ['residualValue', '잔존가치']]

function ConditionTable({ cells, input, onPick }: { cells: ConditionCell[]; input: LeaseInput; onPick: (c: ConditionCell) => void }) {
  const months = [...new Set(cells.map((c) => c.termMonths))]
  const percents = [...new Set(cells.map((c) => c.residualPercent))]
  return (
    <div style={{ overflowX: 'auto' }}>
      <table className="condition-table">
        <thead><tr><th>잔존가치</th>{months.map((m) => <th key={m}>{m}개월</th>)}</tr></thead>
        <tbody>{percents.map((p) => (
          <tr key={p}><th>{p}%</th>{months.map((m) => {
            const c = cells.find((x) => x.termMonths === m && x.residualPercent === p)!
            const chosen = input.termMonths === m && input.residualValue === c.residualValue
            return <td key={m} className={chosen ? 'chosen' : undefined}>{c.payment == null ? '-' : chosen ? won(c.payment) : <Button type="link" size="small" style={{ padding: 0 }} onClick={() => onPick(c)}>{won(c.payment)}</Button>}</td>
          })}</tr>
        ))}</tbody>
      </table>
    </div>
  )
}

function LeaseConsult() {
  const { reference } = useSession()
  const [form] = Form.useForm()
  const [result, setResult] = useState<{ input: LeaseInput; quote: LeaseQuote; cells: ConditionCell[] }>()
  const [customerId, setCustomerId] = useState<number>()
  const [memo, setMemo] = useState('')
  const quote = useAction(async (input: LeaseInput) => {
    const [q, cells] = await Promise.all([api.post<LeaseQuote>('/applications/lease-quote', input), api.post<ConditionCell[]>('/consultations/condition-table', input)])
    return { input, quote: q, cells }
  }, '견적을 계산했습니다', setResult)
  const save = useAction(() => api.post<Consultation>('/consultations', { customerId, quote: result!.input, memo }), '상담을 저장했습니다', () => setMemo(''))
  const pick = (c: ConditionCell) => {
    form.setFieldsValue({ termMonths: c.termMonths, residualValue: c.residualValue })
    quote.mutate({ ...result!.input, termMonths: c.termMonths, residualValue: c.residualValue })
  }
  return (
    <Row gutter={[16, 16]}>
      <Col xs={24} xl={10}>
        <Card title="시뮬레이션 조건">
          <Form form={form} layout="vertical" onFinish={quote.mutate} onValuesChange={() => setResult(undefined)} initialValues={{
            productCode: 'LS-OPERATING', termMonths: 36, vehicleName: '가상 세단', dealerName: '가상모터스', vehiclePrice: 50000000,
            optionPrice: 0, discount: 0, prepayment: 5000000, deposit: 5000000, residualValue: 25000000,
          }}>
            <Row gutter={16}>
              <Col xs={24} md={12}><Form.Item name="productCode" label="상품"><Select options={reference.products.filter((p) => p.productType !== 'CORPORATE_LOAN').map((p) => ({ value: p.productCode, label: p.productName }))} /></Form.Item></Col>
              <Col xs={24} md={12}><Form.Item name="termMonths" label="기간(개월)" rules={required}><InputNumber min={1} max={120} precision={0} style={{ width: '100%' }} /></Form.Item></Col>
              <Col xs={24} md={12}><Form.Item name="vehicleName" label="차량" rules={required}><Input maxLength={100} /></Form.Item></Col>
              <Col xs={24} md={12}><Form.Item name="dealerName" label="판매사" rules={required}><Input maxLength={100} /></Form.Item></Col>
              {MONEY.map(([name, text]) => <Col xs={24} md={12} key={name}><Form.Item name={name} label={text} rules={required}><MoneyInput /></Form.Item></Col>)}
            </Row>
            <Button type="primary" htmlType="submit" loading={quote.isPending}>계산</Button>
          </Form>
        </Card>
      </Col>
      <Col xs={24} xl={14}>
        {!result ? <Card title="견적"><Typography.Text type="secondary">조건을 확인하고 계산을 누르면 견적과 조건표가 나옵니다.</Typography.Text></Card> : (
          <Flex vertical gap={16}>
            <Card title="견적">
              <LeaseTermsView terms={result.quote.terms} />
              <p>만기 예상시세(가상) <Won value={result.quote.marketResidual} />, 총 리스료 <Won value={result.quote.totalPayment} /></p>
              {result.quote.terms.residualValue > result.quote.marketResidual && <Typography.Text type="warning">잔존가치가 예상시세보다 높아 심사에서 조건부 사유가 됩니다.</Typography.Text>}
            </Card>
            <Card title="조건표 (월리스료)">
              <p style={{ marginTop: 0 }}>금액을 누르면 그 조건으로 견적을 바꿉니다. 잔존가치는 차량가격 대비 비율입니다.</p>
              <ConditionTable cells={result.cells} input={result.input} onPick={pick} />
            </Card>
            <Card title="상담 저장">
              <Flex vertical gap={12}>
                <CustomerSelect value={customerId} onChange={setCustomerId} />
                <Input.TextArea aria-label="상담 메모" maxLength={1000} rows={2} placeholder="고객이 원하는 점, 다음 연락일" value={memo} onChange={(e) => setMemo(e.target.value)} />
                <div><Button type="primary" disabled={!customerId} loading={save.isPending} onClick={() => save.mutate(undefined)}>견적과 함께 저장</Button></div>
              </Flex>
            </Card>
          </Flex>
        )}
      </Col>
    </Row>
  )
}

function LoanConsult() {
  const { reference, options } = useSession()
  const navigate = useNavigate()
  const [result, setResult] = useState<{ input: { productCode: string; amount: number; termMonths: number; repaymentMethod: string }; quote: LoanResult }>()
  const quote = useAction(async (input: NonNullable<typeof result>['input']) => ({ input, quote: await api.post<LoanResult>('/consultations/loan-quote', input) }), '계산했습니다', setResult)
  return (
    <Row gutter={[16, 16]}>
      <Col xs={24} xl={10}>
        <Card title="시뮬레이션 조건">
          <Form layout="vertical" onFinish={quote.mutate} onValuesChange={() => setResult(undefined)} initialValues={{ productCode: 'CL-WORK', amount: 100000000, termMonths: 12, repaymentMethod: 'ANNUITY' }}>
            <Form.Item name="productCode" label="상품"><Select options={reference.products.filter((p) => p.productType === 'CORPORATE_LOAN').map((p) => ({ value: p.productCode, label: p.productName }))} /></Form.Item>
            <Form.Item name="amount" label="금액" rules={required}><MoneyInput step={10000000} /></Form.Item>
            <Form.Item name="termMonths" label="기간(개월)" rules={required}><InputNumber min={1} max={120} precision={0} style={{ width: '100%' }} /></Form.Item>
            <Form.Item name="repaymentMethod" label="상환방식"><Radio.Group options={options('REPAYMENT_METHOD')} /></Form.Item>
            <Button type="primary" htmlType="submit" loading={quote.isPending}>계산</Button>
          </Form>
        </Card>
      </Col>
      <Col xs={24} xl={14}>
        <Card title="예상 납입액">
          {!result ? <Typography.Text type="secondary">상환방식을 바꿔 가며 첫 달 납입액과 총 이자를 비교해 보세요.</Typography.Text> : (
            <>
              <Table size="small" pagination={false} rowKey="name" showHeader={false} dataSource={[
                { name: '첫 달 납입액', value: won(result.quote.firstPayment) }, { name: '마지막 달 납입액', value: won(result.quote.lastPayment) },
                { name: '총 이자', value: won(result.quote.totalInterest) }, { name: '예상 금리', value: `연 ${result.quote.rate}%` },
              ]} columns={[{ dataIndex: 'name' }, { dataIndex: 'value', align: 'right' }]} />
              <Button type="primary" style={{ marginTop: 16 }} onClick={() => navigate('/applications/new/corporate', {
                state: { productCode: result.input.productCode, requestAmount: result.input.amount, termMonths: result.input.termMonths, repaymentMethod: result.input.repaymentMethod },
              })}>이 조건으로 신청서 쓰기</Button>
            </>
          )}
        </Card>
      </Col>
    </Row>
  )
}

/** 고객에게 건네는 견적서. 인쇄하면 이 부분만 나온다. */
function QuotePaper({ c }: { c: Consultation }) {
  const rows: [string, number][] = [['차량가격 + 옵션 − 할인', c.vehiclePrice + c.optionPrice - c.discount], ['선납금', c.prepayment], ['보증금', c.deposit], ['잔존가치', c.residualValue]]
  return (
    <div className="paper">
      <h2>견적서</h2>
      <p>{c.customerName} 귀하<br />견적번호 {c.consultationNo} · 작성일 {c.consultDate}</p>
      <table><tbody>
        <tr><th>상품</th><td>{c.productName}, {c.termMonths}개월</td></tr><tr><th>차량 / 판매사</th><td>{c.vehicleName} / {c.dealerName}</td></tr>
        {rows.map(([k, v]) => <tr key={k}><th>{k}</th><td>{won(v)}</td></tr>)}
        <tr className="sum"><th>예상 월리스료 (연 {c.quoteRate}%)</th><td>{won(c.quotePayment)}</td></tr>
      </tbody></table>
      <p>예상 금액이며 심사 결과에 따라 금리와 월리스료가 달라질 수 있습니다. 학습용 가상 문서입니다.</p>
    </div>
  )
}

export default function ConsultPage() {
  const { can } = useSession()
  const navigate = useNavigate()
  const [paper, setPaper] = useState<Consultation>()
  const { data, isLoading } = useQuery({ queryKey: ['consultations'], queryFn: () => api.get<Consultation[]>('/consultations') })
  const apply = useAction((id: number) => api.post<Application>(`/consultations/${id}/application`), '신청서를 만들었습니다', (a) => navigate(`/applications/${a.applicationId}`))
  return (
    <StagePage stage="consult">
      {can('SALES')
        ? <Tabs items={[{ key: 'lease', label: '차량리스', children: <LeaseConsult /> }, { key: 'loan', label: '기업금융', children: <LoanConsult /> }]} />
        : <Typography.Paragraph type="secondary">견적 계산은 영업 담당자(sales1)로 로그인해야 할 수 있습니다.</Typography.Paragraph>}
      <h2 className="section-title">리스 상담 목록</h2>
      <Table rowKey="consultationId" loading={isLoading} dataSource={data} scroll={{ x: 'max-content' }} locale={{ emptyText: '저장한 상담이 없습니다' }} columns={[
        { title: '상담번호', dataIndex: 'consultationNo' }, { title: '상담일', dataIndex: 'consultDate' }, { title: '고객', dataIndex: 'customerName' },
        { title: '차량', dataIndex: 'vehicleName' }, { title: '상품', dataIndex: 'productName' }, { title: '기간', render: (_, r) => `${r.termMonths}개월` },
        { title: '견적 월리스료', align: 'right', render: (_, r) => <Won value={r.quotePayment} /> }, { title: '메모', dataIndex: 'memo' },
        { title: '견적서', render: (_, r) => <Button type="link" size="small" onClick={() => setPaper(r)}>보기</Button> },
        {
          title: '신청', render: (_, r) => r.applicationId ? <Link to={`/applications/${r.applicationId}`}>신청서 보기</Link>
            : can('SALES') && <Button size="small" loading={apply.isPending && apply.variables === r.consultationId} onClick={() => apply.mutate(r.consultationId)}>신청으로 전환</Button>,
        },
      ]} />
      <Modal open={!!paper} onCancel={() => setPaper(undefined)} okText="인쇄" cancelText="닫기" onOk={() => window.print()}>{paper && <QuotePaper c={paper} />}</Modal>
    </StagePage>
  )
}
