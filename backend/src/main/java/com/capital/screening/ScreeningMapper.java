package com.capital.screening;

import com.capital.screening.ScreeningRequests.OpinionInput;
import java.time.LocalDate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ScreeningMapper {
    Screening find(long applicationId);

    Approval approval(long applicationId);

    void insert(Screening screening);

    void updateOpinion(@Param("id") long applicationId, @Param("o") OpinionInput opinion);

    void insertApproval(@Param("id") long id, @Param("applicationId") long applicationId, @Param("level") int level);

    int decide(@Param("applicationId") long applicationId, @Param("decision") String decision,
            @Param("approverId") long approverId, @Param("text") String text, @Param("date") LocalDate date);
}
