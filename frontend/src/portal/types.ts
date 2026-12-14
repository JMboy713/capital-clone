import type { ContractDetail, ContractStatus, Due, LeaseTerms, ProductType } from '../api/types'

export interface MyInfo { customerNo: string; name: string; customerType: 'INDIVIDUAL' | 'SOLE' | 'CORPORATE' }
export interface ProductInfo {
  productCode: string; productName: string; productType: ProductType; minAmount: number; maxAmount: number
  minTerm: number; maxTerm: number; minRate: number; maxRate: number
}
export interface PublicInfo { businessDate: string; products: ProductInfo[] }
export interface LoanQuote { rate: number; firstPayment: number; lastPayment: number; totalInterest: number }
export type Progress = 'RECEIVED' | 'REVIEW' | 'APPROVED' | 'CONDITIONAL' | 'REJECTED' | 'CONTRACTED'
export interface MyApplication {
  applicationId: number; applicationNo: string; productName: string; productType: ProductType; progress: Progress
  requestAmount: number; termMonths: number; applicationDate: string; repaymentMethod: RepaymentMethod; lease?: LeaseTerms
  approvedAmount?: number; approvedRate?: number; firstPayment?: number; contractId?: number
}
export type RepaymentMethod = 'ANNUITY' | 'EQUAL_PRINCIPAL' | 'BULLET'
export interface MyInstallment {
  seq: number; dueDate: string; payment: number; principal: number; interest: number; balance: number
  status: 'PLANNED' | 'UPCOMING' | 'BILLED' | 'OVERDUE' | 'PAID' | 'CLOSED'
}
export interface MyContract {
  contractId: number; contractNo: string; productName: string; productType: ProductType; status: ContractStatus
  principal: number; rate: number; termMonths: number; balance: number; residualValue: number; deposit: number
  startDate?: string; endDate?: string; bankName: string; maskedAccountNo: string; vehicleName?: string; plateNo?: string
  due?: Due; next?: MyInstallment
}
export interface MyContractDetail { contract: MyContract; schedule: MyInstallment[]; receipts: ContractDetail['receipts'] }

export const METHOD: Record<RepaymentMethod, string> = { ANNUITY: '매달 같은 금액', EQUAL_PRINCIPAL: '매달 같은 원금', BULLET: '만기에 원금 한 번에' }
export const PROGRESS: Record<Progress, { text: string; tone: string; help: string }> = {
  RECEIVED: { text: '접수 완료', tone: 'wait', help: '신청서를 받았습니다. 곧 심사를 시작합니다.' },
  REVIEW: { text: '심사 중', tone: 'wait', help: '신용정보와 신청 내용을 확인하고 있습니다.' },
  APPROVED: { text: '승인', tone: 'good', help: '승인되었습니다. 조건을 확인하고 약정하면 계약이 체결됩니다.' },
  CONDITIONAL: { text: '조건부 승인', tone: 'warn', help: '확인할 조건이 있습니다. 담당자의 안내를 받아 계약해 주세요.' },
  REJECTED: { text: '승인 불가', tone: 'bad', help: '아쉽지만 이번 신청은 승인되지 않았습니다. 자세한 사유는 영업점에 문의해 주세요.' },
  CONTRACTED: { text: '계약 체결', tone: 'good', help: '계약이 체결되었습니다.' },
}
export const CONTRACT: Record<ContractStatus, { text: string; tone: string }> = {
  SIGNED: { text: '실행 준비 중', tone: 'wait' }, ACTIVE: { text: '이용 중', tone: 'good' }, OVERDUE: { text: '연체', tone: 'bad' },
  TERMINATED: { text: '중도해지', tone: 'wait' }, MATURED: { text: '만기 종료', tone: 'wait' },
}
