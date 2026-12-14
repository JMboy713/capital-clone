package com.capital.servicing;

import com.capital.servicing.Dashboard.Portfolio;
import com.capital.servicing.Dashboard.StatusCount;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DashboardMapper {
    List<StatusCount> applications();

    List<StatusCount> contracts();

    List<Portfolio> portfolios();
}
