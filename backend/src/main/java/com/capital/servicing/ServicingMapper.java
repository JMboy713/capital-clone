package com.capital.servicing;

import com.capital.calculation.ReceiptAllocator.Allocation;
import com.capital.calculation.TerminationCalculator.Settlement;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ServicingMapper {
    record Recognition(long contractId, int seq, BigDecimal depreciation, BigDecimal prepaidIncome) {
    }

    void insertDisbursement(@Param("id") long contractId, @Param("payee") String payee,
            @Param("amount") BigDecimal amount, @Param("date") LocalDate date, @Param("txNo") String txNo);

    void insertReceipt(@Param("id") long id, @Param("contractId") long contractId, @Param("key") String key,
            @Param("date") LocalDate date, @Param("amount") BigDecimal amount, @Param("channel") String channel);

    void insertAllocation(@Param("id") long receiptId, @Param("a") Allocation allocation);

    List<Receipt> receipts(long contractId);

    void openOverdue(@Param("id") long id, @Param("contractId") long contractId, @Param("date") LocalDate date);

    void closeOverdue(@Param("contractId") long contractId, @Param("date") LocalDate date);

    void insertTermination(@Param("id") long contractId, @Param("date") LocalDate date, @Param("s") Settlement s);

    void insertMaturity(@Param("id") long id, @Param("contractId") long contractId, @Param("option") String option,
            @Param("date") LocalDate date, @Param("vehicleValue") BigDecimal vehicleValue,
            @Param("settlement") BigDecimal settlement, @Param("months") int months);

    /** 응당일이 지났지만 감가상각을 아직 인식하지 않은 운용리스 회차. */
    List<Recognition> unrecognized(LocalDate date);

    void markRecognized(@Param("contractId") long contractId, @Param("seq") int seq);

    List<Long> dueOn(LocalDate date);

    List<Long> newlyOverdue(LocalDate date);
}
