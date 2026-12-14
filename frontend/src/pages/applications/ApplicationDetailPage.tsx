import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, Descriptions, Flex, Form, Input, InputNumber, Radio, Spin, Steps, Table } from 'antd'
import { useParams } from 'react-router'
import { api } from '../../api/client'
import type { ApplicationDetail, ApplicationStatus, Screening } from '../../api/types'
import { CodeTag, Guide, HistoryTable, MoneyInput, PageTitle, Won } from '../../components/common'
import LeaseTermsView from '../../components/LeaseTermsView'
import { NextStep } from '../../components/StageGuide'
import { useAction, useSession } from '../../session'

const STEP: Record<ApplicationStatus, number> = {
  DRAFT: 0, SUBMITTED: 1, SCREENING: 2, APPROVAL_PENDING: 3, APPROVED: 4, CONDITIONAL: 4, REJECTED: 4, CONTRACTED: 5,
}
const GUIDE: Record<ApplicationStatus, string> = {
  DRAFT: '영업 담당자가 내용을 확인하고 접수하면 심사팀으로 넘어갑니다.',
  SUBMITTED: '심사 담당자가 신용정보원, 신용평가사, 국세청 등에서 정보를 조회합니다. 유효한 동의가 있어야 합니다.',
  SCREENING: '자동 심사 결과는 권고일 뿐입니다. 심사 담당자가 지표를 해석해 금액과 금리를 정하고 의견을 남깁니다.',
  APPROVAL_PENDING: '승인금액에 따라 전결권자가 정해집니다. 신청자와 심사자는 승인할 수 없습니다.',
  APPROVED: '영업 담당자가 고객과 계약을 체결합니다. 담보가 있으면 이때 담보권을 설정합니다.',
  CONDITIONAL: '승인조건이 이행되었는지 확인한 뒤 계약할 수 있습니다.',
  REJECTED: '부결된 건은 계약할 수 없습니다. 조건을 바꾸려면 새로 신청해야 합니다.',
  CONTRACTED: '계약이 체결되었습니다. 이후 업무는 계약 화면에서 진행합니다.',
}

function ScreeningCard({ s, lease }: { s: Screening; lease: boolean }) {
  const { label } = useSession()
  const percent = (v?: number) => (v == null ? '-' : `${v}%`)
  return (
    <Card title="심사 (가상 외부정보)">
      <Descriptions size="small" bordered column={{ xs: 1, md: 3 }} items={[
        { key: 1, label: '신용등급', children: `${s.creditGrade}등급 (${s.creditScore}점)` },
        { key: 2, label: '타사 연체', children: `${s.overdueCount}건` },
        { key: 3, label: '사업자 상태', children: label('BUSINESS_STATUS', s.businessStatus) },
        { key: 4, label: lease ? '연소득(사업자는 영업이익)' : '연매출', children: <Won value={s.annualIncome} /> },
        { key: 5, label: '타사 여신', children: <Won value={s.otherDebt} /> },
        ...(lease ? [
          { key: 6, label: '소득 대비 상환부담', children: percent(s.repaymentBurden) },
          { key: 7, label: '만기 예상시세', children: <Won value={s.marketResidual} /> },
        ] : [
          { key: 6, label: '부채비율', children: percent(s.debtRatio) },
          { key: 7, label: '이자보상배율', children: `${s.interestCoverage}배` },
          { key: 8, label: 'LTV', children: s.ltv == null ? '담보 없음' : percent(s.ltv) },
        ]),
        { key: 9, label: '권고 한도', children: <Won value={s.suggestedLimit} /> },
        { key: 10, label: '기준금리', children: percent(s.suggestedRate) },
        { key: 11, label: '자동 권고', children: <CodeTag group="OPINION" code={s.recommendation} /> },
        { key: 12, label: '권고 사유', span: 'filled', children: <span className="prewrap">{s.reasons}</span> },
        ...(s.opinion ? [
          { key: 13, label: '심사의견', children: <CodeTag group="OPINION" code={s.opinion} /> },
          { key: 14, label: '승인금액·금리', children: s.approvedAmount ? <><Won value={s.approvedAmount} /> / {s.approvedRate}%</> : '-' },
          { key: 15, label: '의견 내용', span: 'filled' as const, children: <span className="prewrap">{s.opinionText}</span> },
        ] : []),
      ]} />
    </Card>
  )
}

export default function ApplicationDetailPage() {
  const { id } = useParams()
  const { can, label } = useSession()
  const path = `/applications/${id}`
  const { data, error } = useQuery({ queryKey: ['application', id], queryFn: () => api.get<ApplicationDetail>(path) })
  const submit = useAction(() => api.post(`${path}/submit`), '접수했습니다')
  const screen = useAction(() => api.post(`${path}/screening`), '외부정보를 조회했습니다')
  const opinion = useAction((v: object) => api.post(`${path}/opinion`, v), '심사의견을 등록했습니다')
  const decide = useAction((v: object) => api.post(`${path}/approval`, v), '결재했습니다')
  const [opinionForm] = Form.useForm()
  const rejecting = Form.useWatch('opinion', opinionForm) === 'REJECT'

  if (error) return <Alert type="error" title={error.message} />
  if (!data) return <Spin />
  const { application: a, screening: s, approval } = data
  const lease = a.productType !== 'CORPORATE_LOAN'
  const required = [{ required: true, message: '필수 항목입니다' }]
  return (
    <Flex vertical gap={16}>
      <PageTitle extra={<CodeTag group="APPLICATION_STATUS" code={a.status} />}>{a.applicationNo}</PageTitle>
      <Steps size="small" current={STEP[a.status]} status={a.status === 'REJECTED' ? 'error' : undefined}
        items={['작성', '접수', '심사', '결재', a.status === 'REJECTED' ? '부결' : '승인', '계약'].map((title) => ({ title }))} />
      <Guide title="이 단계에서 하는 일">{GUIDE[a.status]}</Guide>

      {a.status === 'DRAFT' && can('SALES') && (
        <div><Button type="primary" loading={submit.isPending} onClick={() => submit.mutate(undefined)}>접수</Button></div>
      )}
      {a.status === 'SUBMITTED' && can('SCREENER') && (
        <div><Button type="primary" loading={screen.isPending} onClick={() => screen.mutate(undefined)}>외부정보 조회 및 심사 시작</Button></div>
      )}
      {a.status === 'SCREENING' && can('SCREENER') && s && (
        <Card title="심사의견 등록">
          <Form form={opinionForm} layout="vertical" onFinish={opinion.mutate} style={{ maxWidth: 560 }}
            initialValues={{ opinion: s.recommendation, approvedAmount: s.suggestedLimit, approvedRate: s.suggestedRate }}>
            <Form.Item name="opinion" label="의견"><Radio.Group options={['APPROVE', 'CONDITIONAL', 'REJECT'].map((v) => ({ value: v, label: label('OPINION', v) }))} /></Form.Item>
            {!rejecting && (
              <>
                <Form.Item name="approvedAmount" label="승인금액" rules={required} extra={lease && '리스는 신청금액 그대로만 승인할 수 있습니다.'}><MoneyInput disabled={lease} /></Form.Item>
                <Form.Item name="approvedRate" label="금리(연 %)" rules={required}><InputNumber min={0.1} max={20} step={0.1} style={{ width: '100%' }} /></Form.Item>
              </>
            )}
            <Form.Item name="text" label="의견 내용(조건 포함)" rules={required}><Input.TextArea maxLength={1000} rows={3} /></Form.Item>
            <Button type="primary" htmlType="submit" loading={opinion.isPending}>의견 등록</Button>
          </Form>
        </Card>
      )}
      {a.status === 'APPROVAL_PENDING' && can('APPROVER') && approval && (
        <Card title={`결재 (${approval.levelName} 이상)`}>
          <Form layout="vertical" onFinish={decide.mutate} initialValues={{ approved: true }} style={{ maxWidth: 560 }}>
            <Form.Item name="approved" label="결정"><Radio.Group options={[{ value: true, label: '승인' }, { value: false, label: '부결' }]} /></Form.Item>
            <Form.Item name="text" label="결재 의견" rules={required}><Input.TextArea maxLength={1000} /></Form.Item>
            <Button type="primary" htmlType="submit" loading={decide.isPending}>결재</Button>
          </Form>
        </Card>
      )}
      {(a.status === 'APPROVED' || a.status === 'CONDITIONAL') && (
        <Card><NextStep stage="contract" to={`/contract/${id}`}>승인되었습니다. 다음 업무:</NextStep></Card>
      )}

      <Card title="신청 내용">
        <Descriptions size="small" bordered column={{ xs: 1, md: 3 }} items={[
          { key: 1, label: '고객', children: `${a.customerName} (${label('CUSTOMER_TYPE', a.customerType)})` },
          { key: 2, label: '상품', children: a.productName },
          { key: 3, label: '신청일·담당', children: `${a.applicationDate} ${a.applicantName ?? '온라인 신청'}` },
          { key: 4, label: '신청금액', children: <Won value={a.requestAmount} /> },
          { key: 5, label: '기간', children: `${a.termMonths}개월` },
          { key: 6, label: '상환방식', children: label('REPAYMENT_METHOD', data.corporate?.repaymentMethod ?? 'ANNUITY') },
          ...(data.corporate ? [{ key: 7, label: '자금용도', span: 'filled' as const, children: data.corporate.fundPurpose }] : []),
        ]} />
        {data.lease && <div style={{ marginTop: 16 }}><LeaseTermsView terms={data.lease} /></div>}
      </Card>
      {!lease && (
        <Card title="담보·보증">
          <Table size="small" pagination={false} rowKey="collateralId" dataSource={data.collaterals} scroll={{ x: 'max-content' }}
            locale={{ emptyText: '담보 없음' }} columns={[
              { title: '종류', render: (_, r) => label('COLLATERAL_TYPE', r.collateralType) },
              { title: '내용', dataIndex: 'description' },
              { title: '감정가', align: 'right', render: (_, r) => <Won value={r.appraisedValue} /> },
              { title: '선순위', align: 'right', render: (_, r) => <Won value={r.priorLien} /> },
              { title: '담보권', render: (_, r) => (r.registrationNo ? `${r.registrationNo}${r.released ? ' (말소)' : ''}` : '미설정') },
            ]} />
          <Table size="small" pagination={false} rowKey="guarantorId" dataSource={data.guarantors} scroll={{ x: 'max-content' }} style={{ marginTop: 16 }}
            locale={{ emptyText: '보증인 없음' }} columns={[
              { title: '보증인', dataIndex: 'guarantorName' }, { title: '관계', dataIndex: 'relation' },
              { title: '보증금액', align: 'right', render: (_, r) => <Won value={r.guaranteeAmount} /> },
            ]} />
        </Card>
      )}
      {s && <ScreeningCard s={s} lease={lease} />}
      {approval && approval.decision !== 'PENDING' && (
        <Card title="결재 결과">{approval.decidedDate} {approval.approverName}: {approval.decision === 'APPROVED' ? '승인' : '부결'} ({approval.decisionText})</Card>
      )}
      <Card title="처리 이력"><HistoryTable group="APPLICATION_STATUS" rows={data.histories} /></Card>
    </Flex>
  )
}
