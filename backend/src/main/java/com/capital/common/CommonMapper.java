package com.capital.common;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CommonMapper {
    long nextId();

    LocalDate baseDate();

    LocalDate lockBaseDate();

    void updateBaseDate(LocalDate date);

    int countHoliday(LocalDate date);

    BigDecimal parameter(String key);

    List<CommonCode> codes();

    void insertHistory(@Param("id") long id, @Param("type") String type, @Param("entityId") long entityId,
            @Param("from") String from, @Param("to") String to, @Param("reason") String reason,
            @Param("date") LocalDate date);

    List<StatusHistory> histories(@Param("type") String type, @Param("entityId") long entityId);
}
