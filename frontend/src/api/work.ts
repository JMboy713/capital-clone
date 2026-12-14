import type { Due } from './types'

export interface StageCount { stage: string; total: number }
export interface JourneyStep { kind: string; baseDate: string; title: string; detail?: string; cash?: number; actor: string }
export interface Bill {
  billId: number; contractId: number; contractNo: string; customerName: string; productName: string; seq: number
  billNo: string; taxDocumentNo?: string; issuedDate: string; dueDate: string; principal: number; interest: number; settled: boolean
}
export interface Note { noteId: number; noteDate: string; method: string; content: string; promisedDate?: string; createdBy: string }
export interface OverdueItem {
  contractId: number; contractNo: string; customerName: string; productName: string; startDate: string; days: number
  due: Due; lateRate: number; lastNoteDate?: string
}
export interface Accrual {
  contractId: number; contractNo: string; customerName: string; productName: string; accrualDate: string
  elapsedDays: number; amount: number; reversedDate?: string
}
export interface PurchaseOrder {
  contractId: number; orderNo: string; orderDate: string; expectedDate: string; advanceAmount: number
  deliveredDate?: string; inspectionNote?: string
}
export interface Expense {
  expenseId: number; contractId: number; contractNo: string; vehicleName: string; expenseDate: string; kind: string
  bearer: string; payee: string; amount: number; description: string
}
export interface Depreciation {
  contractId: number; contractNo: string; vehicleName: string; cost: number; residualValue: number; accumulated: number; bookValue: number
}
export interface ReturnedVehicle {
  contractId: number; contractNo: string; vehicleName: string; plateNo?: string; bookValue: number
  disposalDate?: string; buyer?: string; salePrice?: number
}
export interface Consultation {
  consultationId: number; consultationNo: string; customerId: number; customerName: string; consultDate: string
  productCode: string; productName: string; vehicleName: string; dealerName: string; vehiclePrice: number; optionPrice: number
  discount: number; prepayment: number; deposit: number; residualValue: number; termMonths: number; quoteRate: number
  quotePayment: number; memo?: string; applicationId?: number; createdBy: string
}
export interface ConditionCell { termMonths: number; residualPercent: number; residualValue: number; payment?: number }
