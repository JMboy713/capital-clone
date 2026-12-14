import { useQuery } from '@tanstack/react-query'
import { Table } from 'antd'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client'
import type { JournalRow } from '../api/types'
import { useSession } from '../session'
import { Won } from './common'

export default function JournalTable({ contractId }: { contractId?: number }) {
  const { label } = useSession()
  const { data, isLoading } = useQuery({
    queryKey: ['journals', contractId],
    queryFn: () => api.get<JournalRow[]>(`/journals${contractId ? `?contractId=${contractId}` : ''}`),
  })
  const first = (r: JournalRow, text: ReactNode) => (r.lineNo === 1 ? text : '')
  return (
    <Table size="small" loading={isLoading} rowKey={(r) => `${r.journalId}-${r.lineNo}`} dataSource={data} scroll={{ x: 'max-content' }}
      pagination={{ pageSize: 20, showSizeChanger: false }} columns={[
        { title: '일자', render: (_, r) => first(r, r.journalDate) },
        ...(contractId ? [] : [{ title: '계약', render: (_: unknown, r: JournalRow) => first(r, <Link to={`/contracts/${r.contractId}`}>{r.contractNo}</Link>) }]),
        { title: '구분', render: (_, r) => first(r, label('JOURNAL_TYPE', r.journalType)) },
        { title: '적요', render: (_, r) => first(r, r.description) },
        { title: '계정', render: (_, r) => `${r.accountCode} ${r.accountName}` },
        { title: '차변', align: 'right', render: (_, r) => (r.side === 'DEBIT' ? <Won value={r.amount} /> : '') },
        { title: '대변', align: 'right', render: (_, r) => (r.side === 'CREDIT' ? <Won value={r.amount} /> : '') },
      ]} />
  )
}
