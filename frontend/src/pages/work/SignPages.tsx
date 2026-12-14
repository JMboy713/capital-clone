import { useQueries, useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, Checkbox, Descriptions, Form, Input, Spin, Table } from 'antd'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../../api/client'
import type { Application, ApplicationDetail, Contract } from '../../api/types'
import { CodeTag, PageTitle, Won } from '../../components/common'
import LeaseTermsView from '../../components/LeaseTermsView'
import StageGuide from '../../components/StageGuide'
import { useAction, useSession } from '../../session'
import { required, StagePage } from './common'

export function SignListPage() {
  const { label } = useSession()
  const results = useQueries({
    queries: ['APPROVED', 'CONDITIONAL'].map((s) => ({ queryKey: ['applications', s], queryFn: () => api.get<Application[]>(`/applications?status=${s}`) })),
  })
  return (
    <StagePage stage="contract">
      <Table rowKey="applicationId" loading={results.some((r) => r.isLoading)} dataSource={results.flatMap((r) => r.data ?? [])} scroll={{ x: 'max-content' }}
        locale={{ emptyText: '계약을 기다리는 승인 건이 없습니다' }} columns={[
          { title: '신청번호', render: (_, r) => <Link to={`/contract/${r.applicationId}`}>{r.applicationNo}</Link> },
          { title: '상태', render: (_, r) => <CodeTag group="APPLICATION_STATUS" code={r.status} /> },
          { title: '구분', render: (_, r) => label('PRODUCT_TYPE', r.productType) }, { title: '고객', dataIndex: 'customerName' },
          { title: '신청금액', align: 'right', render: (_, r) => <Won value={r.requestAmount} /> }, { title: '기간', render: (_, r) => `${r.termMonths}개월` },
        ]} />
    </StagePage>
  )
}

export function SignPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { can } = useSession()
  const { data, error } = useQuery({ queryKey: ['application', id], queryFn: () => api.get<ApplicationDetail>(`/applications/${id}`) })
  const sign = useAction((v: object) => api.post<Contract>('/contracts', { conditionsConfirmed: false, ...v, applicationId: Number(id) }),
    '계약을 체결했습니다', (c) => navigate(c.productType === 'CORPORATE_LOAN' ? `/execution/${c.contractId}` : `/order/${c.contractId}`))
  if (error) return <Alert type="error" title={error.message} />
  if (!data) return <Spin />
  const { application: a, screening: s } = data
  const lease = a.productType !== 'CORPORATE_LOAN'
  const ready = a.status === 'APPROVED' || a.status === 'CONDITIONAL'
  return (
    <>
      <PageTitle extra={<CodeTag group="APPLICATION_STATUS" code={a.status} />}>계약확정 · {a.customerName}</PageTitle>
      <StageGuide stage="contract" />
      <Card title="승인 조건" extra={<Link to={`/applications/${id}`}>신청·심사 내역</Link>} style={{ marginBottom: 16 }}>
        <Descriptions size="small" column={{ xs: 1, md: 4 }} items={[
          { key: 1, label: '상품', children: a.productName }, { key: 2, label: '승인금액', children: <Won value={s?.approvedAmount} /> },
          { key: 3, label: '확정금리', children: s?.approvedRate ? `연 ${s.approvedRate}%` : '-' }, { key: 4, label: '기간', children: `${a.termMonths}개월` },
          ...(s?.opinionText ? [{ key: 5, label: '심사의견', children: s.opinionText, span: 'filled' as const }] : []),
        ]} />
        {data.lease && <div style={{ marginTop: 16 }}><LeaseTermsView terms={data.lease} /></div>}
        {!lease && data.collaterals.length > 0 && <p>계약하면 담보 {data.collaterals.length}건에 담보권을 설정합니다.</p>}
      </Card>
      {!ready ? <Alert type="info" title="계약할 수 있는 상태가 아닙니다." /> : !can('SALES') ? <Alert type="info" title="계약 체결은 영업 담당자(sales1)로 로그인해야 할 수 있습니다." /> : (
        <Card title="계약 체결">
          <Form layout="vertical" onFinish={sign.mutate} style={{ maxWidth: 560 }} initialValues={{ bankName: '가상은행' }}>
            <Form.Item name="bankName" label="은행" rules={required}><Input maxLength={50} /></Form.Item>
            <Form.Item name="accountNo" label={lease ? '자동이체 계좌 (가상번호)' : '지급·자동이체 계좌 (가상번호)'}
              rules={[...required, { pattern: /^[0-9-]{6,30}$/, message: '숫자와 - 로 6자리 이상 입력하세요' }]}><Input maxLength={30} /></Form.Item>
            {a.status === 'CONDITIONAL' && (
              <Form.Item name="conditionsConfirmed" valuePropName="checked" extra={s?.opinionText}
                rules={[{ validator: (_, v) => (v ? Promise.resolve() : Promise.reject(new Error('승인조건 이행을 확인하세요'))) }]}>
                <Checkbox>승인조건이 이행되었음을 확인했습니다</Checkbox>
              </Form.Item>
            )}
            <Button type="primary" htmlType="submit" loading={sign.isPending}>계약 체결</Button>
          </Form>
        </Card>
      )}
    </>
  )
}
