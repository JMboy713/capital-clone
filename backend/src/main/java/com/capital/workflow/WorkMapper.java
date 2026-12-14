package com.capital.workflow;

import com.capital.contract.Contract;
import com.capital.workflow.WorkRecords.Accrual;
import com.capital.workflow.WorkRecords.Bill;
import com.capital.workflow.WorkRecords.BillTarget;
import com.capital.workflow.WorkRecords.JourneyStep;
import com.capital.workflow.WorkRecords.Note;
import com.capital.workflow.WorkRecords.OpenAccrual;
import com.capital.workflow.WorkRecords.OpenOverdue;
import com.capital.workflow.WorkRecords.StageCount;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WorkMapper {
    List<StageCount> counts(LocalDate today);

    /** 해당 업무에서 다룰 계약 목록. */
    List<Contract> contracts(@Param("work") Work work, @Param("today") LocalDate today);

    List<JourneyStep> journey(long contractId);

    List<BillTarget> billTargets(@Param("until") LocalDate until);

    void insertBill(@Param("id") long id, @Param("t") BillTarget target, @Param("no") String no,
            @Param("taxNo") String taxNo, @Param("date") LocalDate date);

    List<Bill> bills(@Param("contractId") Long contractId);

    List<Note> notes(long contractId);

    void insertNote(@Param("id") long id, @Param("contractId") long contractId, @Param("date") LocalDate date,
            @Param("n") WorkRequests.NoteInput input);

    List<OpenOverdue> overdues();

    List<Accrual> accruals();

    /** 정상 상태의 전체 계약. 화면 목록과 달리 건수를 제한하지 않는다. */
    List<Long> activeContracts();

    int countAccrual(LocalDate date);

    void insertAccrual(@Param("contractId") long contractId, @Param("date") LocalDate date, @Param("days") long days,
            @Param("amount") BigDecimal amount);

    List<OpenAccrual> openAccruals(LocalDate before);

    void reverseAccrual(@Param("a") OpenAccrual accrual, @Param("date") LocalDate date);
}
