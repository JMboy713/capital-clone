import { useQuery } from '@tanstack/react-query'
import { Button, Flex, Select, Table } from 'antd'
import { Link, useSearchParams } from 'react-router'
import { api } from '../../api/client'
import type { Application } from '../../api/types'
import { CodeTag, PageTitle, Won } from '../../components/common'
import StageGuide from '../../components/StageGuide'
import { useSession } from '../../session'

export default function ApplicationsPage() {
  const { can, options, label } = useSession()
  const [params, setParams] = useSearchParams()
  const status = params.get('status') ?? undefined
  const { data, isLoading } = useQuery({
    queryKey: ['applications', status],
    queryFn: () => api.get<Application[]>(`/applications${status ? `?status=${status}` : ''}`),
  })
  return (
    <>
      <PageTitle extra={can('SALES') && (
        <Flex gap={8}>
          <Link to="/applications/new/corporate"><Button type="primary">기업금융 신청</Button></Link>
          <Link to="/consult"><Button>차량리스 상담·신청</Button></Link>
        </Flex>
      )}>가계약/심사</PageTitle>
      <StageGuide stage="screening" />
      <Select
        allowClear placeholder="전체 상태" value={status} options={options('APPLICATION_STATUS')} style={{ width: 160, marginBottom: 16 }}
        onChange={(v) => setParams(v ? { status: v } : {})}
      />
      <Table
        rowKey="applicationId" loading={isLoading} dataSource={data} scroll={{ x: 'max-content' }}
        columns={[
          { title: '신청번호', render: (_, r) => <Link to={`/applications/${r.applicationId}`}>{r.applicationNo}</Link> },
          { title: '상태', render: (_, r) => <CodeTag group="APPLICATION_STATUS" code={r.status} /> },
          { title: '구분', render: (_, r) => label('PRODUCT_TYPE', r.productType) },
          { title: '상품', dataIndex: 'productName' },
          { title: '고객', dataIndex: 'customerName' },
          { title: '신청금액', align: 'right', render: (_, r) => <Won value={r.requestAmount} /> },
          { title: '기간', align: 'right', render: (_, r) => `${r.termMonths}개월` },
          { title: '담당', render: (_, r) => r.applicantName ?? '온라인 신청' },
          { title: '신청일', dataIndex: 'applicationDate' },
        ]}
      />
    </>
  )
}
