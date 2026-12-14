package com.capital.contract;

import com.capital.calculation.Installment;
import com.capital.calculation.ScheduleRow;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ContractMapper {
    List<Contract> findAll(@Param("status") ContractStatus status);

    List<Contract> findByCustomer(long customerId);

    Contract find(long id);

    Long lock(long id);

    LeaseVehicle vehicle(long id);

    List<ScheduleRow> schedule(long id);

    void insert(Contract contract);

    void insertVehicle(@Param("id") long id, @Param("v") LeaseVehicle vehicle);

    void registerVehicle(@Param("id") long id, @Param("plateNo") String plateNo, @Param("chassisNo") String chassisNo,
            @Param("policyNo") String policyNo, @Param("date") LocalDate date);

    int updateStatus(@Param("id") long id, @Param("from") ContractStatus from, @Param("to") ContractStatus to);

    void updateTerm(@Param("id") long id, @Param("start") LocalDate start, @Param("end") LocalDate end,
            @Param("months") int months, @Param("residual") BigDecimal residual);

    void insertInstallment(@Param("id") long id, @Param("i") Installment installment,
            @Param("depreciation") BigDecimal depreciation, @Param("prepaidIncome") BigDecimal prepaidIncome);

    void pay(@Param("id") long id, @Param("seq") int seq, @Param("principal") BigDecimal principal,
            @Param("interest") BigDecimal interest, @Param("lateUnpaid") BigDecimal lateUnpaid,
            @Param("date") LocalDate date);

    void addCost(@Param("id") long id, @Param("amount") BigDecimal amount);
}
