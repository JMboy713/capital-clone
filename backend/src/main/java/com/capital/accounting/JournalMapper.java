package com.capital.accounting;

import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface JournalMapper {
    void insert(@Param("id") long id, @Param("contractId") long contractId, @Param("date") LocalDate date,
            @Param("type") String type, @Param("description") String description);

    void insertLine(@Param("id") long id, @Param("no") int no, @Param("line") JournalEntry.Line line,
            @Param("code") String code, @Param("name") String name);

    List<JournalRow> find(@Param("contractId") Long contractId);
}
