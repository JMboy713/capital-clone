import { DeleteOutlined, PlusOutlined } from '@ant-design/icons'
import { Button, Card, Col, Form, Input, InputNumber, Row, Select } from 'antd'
import { useLocation, useNavigate } from 'react-router'
import { api } from '../../api/client'
import type { Application } from '../../api/types'
import { Guide, MoneyInput, PageTitle, won } from '../../components/common'
import CustomerSelect from '../../components/CustomerSelect'
import { useAction, useSession } from '../../session'

export default function CorporateFormPage() {
  const { reference, options } = useSession()
  const navigate = useNavigate()
  // 상담 화면에서 계산한 조건을 이어받는다.
  const consulted = useLocation().state as object | null
  const [form] = Form.useForm()
  const products = reference.products.filter((p) => p.productType === 'CORPORATE_LOAN')
  const productCode = Form.useWatch('productCode', form)
  const product = products.find((p) => p.productCode === productCode)
  const create = useAction(
    (v: object) => api.post<Application>('/applications/corporate', v), '신청서를 작성했습니다',
    (a) => navigate(`/applications/${a.applicationId}`),
  )
  const required = [{ required: true, message: '필수 항목입니다' }]
  return (
    <>
      <PageTitle>기업금융 신청</PageTitle>
      <Guide title="이 단계에서 하는 일">
        법인이 돈을 어디에 쓰는지(운전자금·시설자금), 무엇으로 갚고 무엇을 담보로 맡기는지 정리합니다. 담보가 없으면 신용 취급이 되어 심사가 까다로워집니다.
      </Guide>
      <Form form={form} layout="vertical" onFinish={create.mutate}
        initialValues={{ productCode: 'CL-WORK', repaymentMethod: 'ANNUITY', termMonths: 12, collaterals: [], guarantors: [], ...consulted }}>
        <Card title="신청 내용" style={{ marginBottom: 16 }}>
          <Row gutter={16}>
            <Col xs={24} md={12}><Form.Item name="customerId" label="법인 고객" rules={required}><CustomerSelect type="CORPORATE" /></Form.Item></Col>
            <Col xs={24} md={12}>
              <Form.Item name="productCode" label="상품" extra={product && `${won(product.minAmount)} ~ ${won(product.maxAmount)}, ${product.minTerm}~${product.maxTerm}개월`}>
                <Select options={products.map((p) => ({ value: p.productCode, label: p.productName }))} />
              </Form.Item>
            </Col>
            <Col xs={24} md={8}><Form.Item name="requestAmount" label="신청금액" rules={required}><MoneyInput /></Form.Item></Col>
            <Col xs={24} md={8}><Form.Item name="termMonths" label="기간(개월)" rules={required}><InputNumber min={1} max={120} precision={0} style={{ width: '100%' }} /></Form.Item></Col>
            <Col xs={24} md={8}><Form.Item name="repaymentMethod" label="상환방식"><Select options={options('REPAYMENT_METHOD')} /></Form.Item></Col>
            <Col span={24}><Form.Item name="fundPurpose" label="자금용도" rules={required}><Input.TextArea maxLength={500} placeholder="예: 원자재 구입 대금" /></Form.Item></Col>
          </Row>
        </Card>
        <Card title="담보" style={{ marginBottom: 16 }}>
          <Form.List name="collaterals">
            {(fields, { add, remove }) => (
              <>
                {fields.map(({ key, name }) => (
                  <Row gutter={16} key={key} align="middle">
                    <Col xs={24} md={4}><Form.Item name={[name, 'collateralType']} label="종류" rules={required}><Select options={options('COLLATERAL_TYPE')} /></Form.Item></Col>
                    <Col xs={24} md={8}><Form.Item name={[name, 'description']} label="내용" rules={required}><Input maxLength={200} /></Form.Item></Col>
                    <Col xs={24} md={5}><Form.Item name={[name, 'appraisedValue']} label="감정가" rules={required}><MoneyInput min={1} /></Form.Item></Col>
                    <Col xs={20} md={5}><Form.Item name={[name, 'priorLien']} label="선순위 설정액" rules={required}><MoneyInput /></Form.Item></Col>
                    <Col xs={4} md={2}><Button aria-label="담보 삭제" icon={<DeleteOutlined />} onClick={() => remove(name)} /></Col>
                  </Row>
                ))}
                <Button icon={<PlusOutlined />} onClick={() => add({ collateralType: 'REAL_ESTATE', priorLien: 0 })}>담보 추가</Button>
              </>
            )}
          </Form.List>
        </Card>
        <Card title="보증인" style={{ marginBottom: 16 }}>
          <Form.List name="guarantors">
            {(fields, { add, remove }) => (
              <>
                {fields.map(({ key, name }) => (
                  <Row gutter={16} key={key} align="middle">
                    <Col xs={24} md={7}><Form.Item name={[name, 'guarantorName']} label="성명" rules={required}><Input maxLength={50} /></Form.Item></Col>
                    <Col xs={24} md={7}><Form.Item name={[name, 'relation']} label="관계" rules={required}><Input maxLength={50} placeholder="예: 대표이사" /></Form.Item></Col>
                    <Col xs={20} md={8}><Form.Item name={[name, 'guaranteeAmount']} label="보증금액" rules={required}><MoneyInput min={1} /></Form.Item></Col>
                    <Col xs={4} md={2}><Button aria-label="보증인 삭제" icon={<DeleteOutlined />} onClick={() => remove(name)} /></Col>
                  </Row>
                ))}
                <Button icon={<PlusOutlined />} onClick={() => add()}>보증인 추가</Button>
              </>
            )}
          </Form.List>
        </Card>
        <Button type="primary" htmlType="submit" loading={create.isPending}>신청서 저장</Button>
      </Form>
    </>
  )
}
