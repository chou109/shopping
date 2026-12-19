package com.neuedu.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface DashboardMapper {
    Map<String, Object> summary();

    List<Map<String, Object>> salesTrend(@Param("start") LocalDate start);

    List<Map<String, Object>> reviewPeriods(@Param("previousStart") LocalDate previousStart,
                                            @Param("start") LocalDate start, @Param("end") LocalDate end);

    List<Map<String, Object>> categoryStats();

    List<Map<String, Object>> orderDistribution();

    List<Map<String, Object>> orderRows(@Param("group") String group, @Param("day") LocalDate day,
                                        @Param("endDay") LocalDate endDay,
                                        @Param("orderNo") String orderNo, @Param("limit") Integer limit);
}
