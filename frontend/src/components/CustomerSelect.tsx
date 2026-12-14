import { useQuery } from '@tanstack/react-query'
import { Select } from 'antd'
import { api } from '../api/client'
import type { Customer, CustomerType } from '../api/types'
import { useSession } from '../session'

/** Form.Item 안에서 쓰는 고객 선택. */
export default function CustomerSelect({ type, ...field }: { type?: CustomerType; value?: number; onChange?: (id: number) => void; id?: string }) {
  const { label } = useSession()
  const { data, isLoading } = useQuery({ queryKey: ['customers', ''], queryFn: () => api.get<Customer[]>('/customers') })
  return (
    <Select
      {...field} loading={isLoading} placeholder="고객을 선택하세요" showSearch={{ optionFilterProp: 'label' }}
      options={data?.filter((c) => !type || c.customerType === type).map((c) => ({
        value: c.customerId, label: `${c.customerName} (${label('CUSTOMER_TYPE', c.customerType)}, ${c.customerNo})`,
      }))}
    />
  )
}
