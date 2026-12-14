import { useQuery } from '@tanstack/react-query'
import { Alert, Card, Descriptions, Flex, Spin, Table, type TableColumnsType } from 'antd'
import type { ReactNode } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../../api/client'
import type { Contract, ContractDetail } from '../../api/types'
import { CodeTag, PageTitle, Won } from '../../components/common'
import StageGuide, { stageOf } from '../../components/StageGuide'
import type { StageKey } from '../../guide/content'
import { useSession } from '../../session'

export const required = [{ required: true, message: '필수 항목입니다' }]

export const isLease = (c: Contract) => c.productType !== 'CORPORATE_LOAN'

/** 업무 화면 공통 머리말: 제목과 입문 설명. */
export function StagePage({ stage, extra, children }: { stage: StageKey; extra?: ReactNode; children: ReactNode }) {
  return (
    <>
      <PageTitle extra={extra}>{stageOf(stage).title}</PageTitle>
      <StageGuide stage={stage} />
      {children}
    </>
  )
}

/** 그 업무에서 처리할 계약 목록. 누르면 업무별 상세 화면으로 간다. */
export function ContractList({ stage, empty, columns = [], path = `/${stage}` }: {
  stage: 'order' | 'execution' | 'ledger' | 'billing' | 'closeout' | 'asset'; empty: string; columns?: TableColumnsType<Contract>; path?: string
}) {
  const { label } = useSession()
  const { data, isLoading, error } = useQuery({
    queryKey: ['work', 'contracts', stage], queryFn: () => api.get<Contract[]>(`/work/contracts?work=${stage.toUpperCase()}`),
  })
  if (error) return <Alert type="error" title={error.message} />
  return (
    <Table rowKey="contractId" loading={isLoading} dataSource={data} scroll={{ x: 'max-content' }} locale={{ emptyText: empty }} columns={[
      { title: '계약번호', render: (_, r) => <Link to={`${path}/${r.contractId}`}>{r.contractNo}</Link> },
      { title: '상태', render: (_, r) => <CodeTag group="CONTRACT_STATUS" code={r.status} /> },
      { title: '구분', render: (_, r) => label('PRODUCT_TYPE', r.productType) },
      { title: '고객', dataIndex: 'customerName' },
      { title: '원금', align: 'right', render: (_, r) => <Won value={r.principal} /> },
      ...columns,
    ]} />
  )
}

/** 계약 한 건을 다루는 업무별 상세 화면의 틀. */
export function ContractWork({ stage, children }: { stage: StageKey; children: (data: ContractDetail, id: string) => ReactNode }) {
  const { id = '' } = useParams()
  const { label } = useSession()
  const { data, error } = useQuery({ queryKey: ['contract', id], queryFn: () => api.get<ContractDetail>(`/contracts/${id}`) })
  if (error) return <Alert type="error" title={error.message} />
  if (!data) return <Spin />
  const c = data.contract
  return (
    <>
      <PageTitle extra={<CodeTag group="CONTRACT_STATUS" code={c.status} />}>{stageOf(stage).title} · {c.customerName}</PageTitle>
      <StageGuide stage={stage} />
      <Flex vertical gap={16}>
        <Card title="계약" extra={<Link to={`/contracts/${id}`}>실행원장 보기</Link>}>
          <Descriptions size="small" column={{ xs: 1, md: 3 }} items={[
            { key: 1, label: '계약번호', children: c.contractNo }, { key: 2, label: '상품', children: label('PRODUCT_TYPE', c.productType) },
            { key: 3, label: isLease(c) ? '리스 이용금액' : '대출원금', children: <Won value={c.principal} /> },
            ...(data.vehicle ? [{ key: 4, label: '차량', children: `${data.vehicle.vehicleName} ${data.vehicle.plateNo ?? ''}` }, { key: 5, label: '판매사', children: data.vehicle.dealerName }] : []),
            { key: 6, label: '기간', children: c.startDate ? `${c.startDate} ~ ${c.endDate}` : `${c.termMonths}개월 (실행 전)` },
          ]} />
        </Card>
        {children(data, id)}
      </Flex>
    </>
  )
}

export const OperatorOnly = () => <Alert type="info" title="처리는 운영 담당자(ops1)로 로그인해야 할 수 있습니다." />
