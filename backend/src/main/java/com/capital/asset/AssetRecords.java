package com.capital.asset;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 물건(리스 차량) 관리에서 남는 기록. */
public final class AssetRecords {
    private AssetRecords() {
    }

    /** deliveredDate는 인수 검수가 끝난 뒤에만 있다. */
    public record PurchaseOrder(long contractId, String orderNo, LocalDate orderDate, LocalDate expectedDate,
            BigDecimal advanceAmount, LocalDate deliveredDate, String inspectionNote) {
    }

    public record Expense(long expenseId, long contractId, String contractNo, String vehicleName,
            LocalDate expenseDate, String kind, String bearer, String payee, BigDecimal amount, String description) {
    }

    /** 운용리스 차량의 장부 현황. bookValue = cost - accumulated */
    public record Depreciation(long contractId, String contractNo, String vehicleName, BigDecimal cost,
            BigDecimal residualValue, BigDecimal accumulated, BigDecimal bookValue) {
    }

    /** 반납받아 회사가 보유 중이거나 이미 판 차량. salePrice가 없으면 보유 중이다. */
    public record ReturnedVehicle(long contractId, String contractNo, String vehicleName, String plateNo,
            BigDecimal bookValue, LocalDate disposalDate, String buyer, BigDecimal salePrice) {
    }
}
