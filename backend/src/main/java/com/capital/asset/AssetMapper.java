package com.capital.asset;

import com.capital.asset.AssetRecords.Depreciation;
import com.capital.asset.AssetRecords.Expense;
import com.capital.asset.AssetRecords.PurchaseOrder;
import com.capital.asset.AssetRecords.ReturnedVehicle;
import com.capital.asset.AssetRequests.ExpenseInput;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AssetMapper {
    PurchaseOrder order(long contractId);

    void insertOrder(@Param("id") long contractId, @Param("no") String no, @Param("date") LocalDate date,
            @Param("expected") LocalDate expected, @Param("advance") BigDecimal advance, @Param("txNo") String txNo);

    int deliver(@Param("id") long contractId, @Param("date") LocalDate date, @Param("note") String note);

    /** contractId가 null이면 최근 비용 전체. */
    List<Expense> expenses(@Param("contractId") Long contractId);

    void insertExpense(@Param("id") long id, @Param("contractId") long contractId, @Param("date") LocalDate date,
            @Param("e") ExpenseInput input, @Param("txNo") String txNo);

    List<Depreciation> depreciations();

    List<ReturnedVehicle> returnedVehicles();

    ReturnedVehicle returnedVehicle(long contractId);

    void insertDisposal(@Param("id") long contractId, @Param("date") LocalDate date, @Param("buyer") String buyer,
            @Param("bookValue") BigDecimal bookValue, @Param("salePrice") BigDecimal salePrice);
}
