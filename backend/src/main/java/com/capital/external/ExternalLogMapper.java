package com.capital.external;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ExternalLogMapper {
    void insert(@Param("id") long id, @Param("institution") String institution, @Param("operation") String operation,
            @Param("subject") String subject, @Param("success") boolean success, @Param("summary") String summary);

    List<ExternalCallLog> recent();
}
