package com.capital.portal;

import com.capital.application.LeaseTerms;
import com.capital.calculation.DueAmount;
import com.capital.calculation.RepaymentMethod;
import com.capital.contract.ContractStatus;
import com.capital.product.ProductType;
import com.capital.servicing.Receipt;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 고객에게 보여 줄 항목만 담는다. 신용등급, 심사의견, 결재 내용, 회계 항목은 넣지 않는다. */
public final class PortalViews {
    private PortalViews() {
    }

    public record Me(String customerNo, String name, String customerType) {
    }

    public record ProductInfo(String productCode, String productName, ProductType productType, BigDecimal minAmount,
            BigDecimal maxAmount, int minTerm, int maxTerm, BigDecimal minRate, BigDecimal maxRate) {
    }

    public record PublicInfo(LocalDate businessDate, List<ProductInfo> products) {
    }

    /** 내부 상태(심사중, 결재대기 등)를 고객이 이해할 단계로 묶는다. */
    public enum Progress {
        RECEIVED, REVIEW, APPROVED, CONDITIONAL, REJECTED, CONTRACTED
    }

    /** 승인 조건(금액, 금리, 납입액)은 승인된 뒤에만 채워진다. */
    public record MyApplication(long applicationId, String applicationNo, String productName, ProductType productType,
            Progress progress, BigDecimal requestAmount, int termMonths, LocalDate applicationDate,
            RepaymentMethod repaymentMethod, LeaseTerms lease, BigDecimal approvedAmount, BigDecimal approvedRate,
            BigDecimal firstPayment, Long contractId) {
    }

    public enum InstallmentStatus {
        PLANNED, UPCOMING, BILLED, OVERDUE, PAID, CLOSED
    }

    public record MyInstallment(int seq, LocalDate dueDate, BigDecimal payment, BigDecimal principal,
            BigDecimal interest, BigDecimal balance, InstallmentStatus status) {
    }

    /** due는 이용 중인 계약에만, next는 아직 청구되지 않은 다음 회차가 있을 때만 있다. */
    public record MyContract(long contractId, String contractNo, String productName, ProductType productType,
            ContractStatus status, BigDecimal principal, BigDecimal rate, int termMonths, BigDecimal balance,
            BigDecimal residualValue, BigDecimal deposit, LocalDate startDate, LocalDate endDate, String bankName,
            String maskedAccountNo, String vehicleName, String plateNo, DueAmount due, MyInstallment next) {
    }

    public record MyContractDetail(MyContract contract, List<MyInstallment> schedule, List<Receipt> receipts) {
    }
}
