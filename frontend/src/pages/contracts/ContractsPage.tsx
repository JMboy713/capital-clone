import { useQuery } from '@tanstack/react-query'
import { Select, Table } from 'antd'
import { Link, useSearchParams } from 'react-router'
import { api } from '../../api/client'
import type { Contract } from '../../api/types'
import { CodeTag, PageTitle, Won } from '../../components/common'
import StageGuide from '../../components/StageGuide'
import { useSession } from '../../session'

export default function ContractsPage() {
  const { options, label } = useSession()
  const [params, setParams] = useSearchParams()
  const status = params.get('status') ?? undefined
  const { data, isLoading } = useQuery({
    queryKey: ['contracts', status],
    queryFn: () => api.get<Contract[]>(`/contracts${status ? `?status=${status}` : ''}`),
  })
  return (
    <>
      <PageTitle>실행원장/상환스케줄</PageTitle>
      <StageGuide stage="ledger" />
      <Select allowClear placeholder="전체 상태" value={status} options={options('CONTRACT_STATUS')} style={{ width: 160, marginBottom: 16 }}
        onChange={(v) => setParams(v ? { status: v } : {})} />
      <Table rowKey="contractId" loading={isLoading} dataSource={data} scroll={{ x: 'max-content' }} columns={[
        { title: '계약번호', render: (_, r) => <Link to={`/contracts/${r.contractId}`}>{r.contractNo}</Link> },
        { title: '상태', render: (_, r) => <CodeTag group="CONTRACT_STATUS" code={r.status} /> },
        { title: '구분', render: (_, r) => label('PRODUCT_TYPE', r.productType) },
        { title: '고객', dataIndex: 'customerName' },
        { title: '원금', align: 'right', render: (_, r) => <Won value={r.principal} /> },
        { title: '금리', align: 'right', render: (_, r) => `${r.rate}%` },
        { title: '납부 원금', align: 'right', render: (_, r) => <Won value={r.paidPrincipal} /> },
        { title: '실행일', dataIndex: 'startDate' },
        { title: '만기일', dataIndex: 'endDate' },
      ]} />
    </>
  )
}
