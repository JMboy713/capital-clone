package com.capital.consulting;

import com.capital.application.ApplicationRequests.LeaseQuote;
import com.capital.application.LeaseTerms;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ConsultationMapper {
    List<Consultation> findAll();

    Consultation find(long id);

    void insert(@Param("id") long id, @Param("no") String no, @Param("customerId") long customerId,
            @Param("date") LocalDate date, @Param("q") LeaseQuote quote, @Param("t") LeaseTerms terms,
            @Param("memo") String memo);

    /** 아직 신청으로 이어지지 않은 상담만 연결한다. */
    int linkApplication(@Param("id") long id, @Param("applicationId") long applicationId);
}
