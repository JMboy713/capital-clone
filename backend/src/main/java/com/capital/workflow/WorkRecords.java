package com.capital.workflow;

import com.capital.calculation.DueAmount;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class WorkRecords {
    private WorkRecords() {
    }

    /** 업무흐름도의 단계별로 처리를 기다리는 건수. */
    public record StageCount(String stage, int total) {
    }

    /** 한 계약이 지나온 길. kind는 APPLICATION, CONTRACT, ORDER, DELIVERY, NOTE, BILL 또는 전표 종류다. cash는 회사 통장의 증감이다(+ 입금, - 출금). */
    public record JourneyStep(String kind, LocalDate baseDate, String title, String detail, BigDecimal cash,
            String actor) {
    }

    public record Bill(long billId, long contractId, String contractNo, String customerName, String productName,
            int seq, String billNo, String taxDocumentNo, LocalDate issuedDate, LocalDate dueDate,
            BigDecimal principal, BigDecimal interest, boolean settled) {
    }

    /** 발행 대상 회차. */
    public record BillTarget(long contractId, int seq, LocalDate dueDate, BigDecimal principal, BigDecimal interest,
            boolean lease) {
    }

    public record Note(long noteId, LocalDate noteDate, String method, String content, LocalDate promisedDate,
            String createdBy) {
    }

    public record OpenOverdue(long contractId, LocalDate startDate, LocalDate lastNoteDate) {
    }

    public record OverdueItem(long contractId, String contractNo, String customerName, String productName,
            LocalDate startDate, long days, DueAmount due, BigDecimal lateRate, LocalDate lastNoteDate) {
    }

    public record Accrual(long contractId, String contractNo, String customerName, String productName,
            LocalDate accrualDate, int elapsedDays, BigDecimal amount, LocalDate reversedDate) {
    }

    /** 되돌리지 않은 미수수익. */
    public record OpenAccrual(long contractId, LocalDate accrualDate, BigDecimal amount) {
    }
}
