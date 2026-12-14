export type Role = 'SALES' | 'SCREENER' | 'APPROVER' | 'OPERATIONS' | 'ADMIN'
export type ProductType = 'CORPORATE_LOAN' | 'FINANCE_LEASE' | 'OPERATING_LEASE'
export type CustomerType = 'INDIVIDUAL' | 'SOLE' | 'CORPORATE'
export type ApplicationStatus =
  | 'DRAFT' | 'SUBMITTED' | 'SCREENING' | 'APPROVAL_PENDING' | 'APPROVED' | 'CONDITIONAL' | 'REJECTED' | 'CONTRACTED'
export type ContractStatus = 'SIGNED' | 'ACTIVE' | 'OVERDUE' | 'TERMINATED' | 'MATURED'

export interface Me { employeeId: number; loginId: string; name: string; role: Role; approvalLevel: number }
export interface Product {
  productCode: string; productName: string; productType: ProductType
  minAmount: number; maxAmount: number; minTerm: number; maxTerm: number; terminationFeeRate: number
}
export interface Reference {
  businessDate: string
  codes: { groupCode: string; code: string; codeName: string }[]
  products: Product[]
  rates: { productCode: string; gradeFrom: number; gradeTo: number; rate: number }[]
  authorities: { approvalLevel: number; levelName: string; maxAmount: number }[]
}
export interface Customer {
  customerId: number; customerNo: string; customerType: CustomerType; customerName: string; maskedIdNo: string
  phone?: string; address?: string; ceoName?: string; industry?: string; establishedDate?: string; consentExpiry?: string
}
export interface History {
  fromStatus?: string; toStatus: string; reason?: string; baseDate: string; createdBy: string; createdAt: string
}
export interface Application {
  applicationId: number; applicationNo: string; customerId: number; customerName: string; customerType: CustomerType
  productCode: string; productName: string; productType: ProductType; status: ApplicationStatus
  requestAmount: number; termMonths: number; applicantId?: number; applicantName?: string; applicationDate: string
}
export interface LeaseTerms {
  vehicleName: string; dealerName: string; vehiclePrice: number; optionPrice: number; discount: number
  acquisitionTax: number; acquisitionCost: number; prepayment: number; deposit: number; residualValue: number
  quoteRate: number; quotePayment: number
}
export interface LeaseQuote { terms: LeaseTerms; financedAmount: number; totalPayment: number; marketResidual: number }
export interface Screening {
  screenerId: number; creditScore: number; creditGrade: number; overdueCount: number; businessStatus: string
  annualIncome: number; otherDebt: number; debtRatio?: number; interestCoverage?: number; ltv?: number
  repaymentBurden?: number; marketResidual?: number; recommendation: string; reasons: string
  suggestedLimit: number; suggestedRate: number
  opinion?: string; opinionText?: string; approvedAmount?: number; approvedRate?: number
}
export interface ApplicationDetail {
  application: Application
  corporate?: { fundPurpose: string; repaymentMethod: string }
  lease?: LeaseTerms
  collaterals: {
    collateralId: number; collateralType: string; description: string; appraisedValue: number; priorLien: number
    registrationNo?: string; released: boolean
  }[]
  guarantors: { guarantorId: number; guarantorName: string; relation: string; guaranteeAmount: number }[]
  screening?: Screening
  approval?: {
    requiredLevel: number; levelName: string; decision: string; approverName?: string; decisionText?: string; decidedDate?: string
  }
  histories: History[]
}
export interface Contract {
  contractId: number; contractNo: string; applicationId: number; customerName: string; productName: string
  productType: ProductType; status: ContractStatus; principal: number; rate: number; termMonths: number
  repaymentMethod: string; residualValue: number; deposit: number; prepayment: number; acquisitionCost: number
  bankName: string; maskedAccountNo: string; contractDate: string; startDate?: string; endDate?: string
  unpaidCost: number; paidPrincipal: number
}
export interface ScheduleRow {
  seq: number; periodEnd: string; dueDate: string; principal: number; interest: number; balance: number
  paidPrincipal: number; paidInterest: number; lateUnpaid: number; depreciation: number
}
export interface Due { cost: number; late: number; interest: number; principal: number; total: number }
export interface ContractDetail {
  contract: Contract
  vehicle?: {
    vehicleName: string; dealerName: string; vehiclePrice: number; plateNo?: string; chassisNo?: string
    insurancePolicyNo?: string; registeredDate?: string
  }
  schedule: ScheduleRow[]
  due?: Due
  receipts: {
    receiptId: number; receiptDate: string; amount: number; channel: string; seq: number; kind: string; allocatedAmount: number
  }[]
  histories: History[]
}
export interface Settlement {
  unduePrincipal: number; due: Due; accruedInterest: number; fee: number; deposit: number; vehicleValue: number; total: number
}
export interface JournalRow {
  journalId: number; contractId: number; contractNo: string; journalDate: string; journalType: string; description: string
  lineNo: number; side: 'DEBIT' | 'CREDIT'; accountCode: string; accountName: string; amount: number
}
export interface ExternalCall {
  logId: number; institution: string; operation: string; subject: string; success: boolean; responseSummary: string
  createdBy: string; createdAt: string
}
export interface Dashboard {
  applications: { status: ApplicationStatus; total: number }[]
  contracts: { status: ContractStatus; total: number }[]
  portfolios: { productType: ProductType; contractCount: number; balance: number; overdueBalance: number }[]
}
export interface ClosingResult { businessDate: string; days: number; debited: number; debitFailed: number; newOverdue: number }
