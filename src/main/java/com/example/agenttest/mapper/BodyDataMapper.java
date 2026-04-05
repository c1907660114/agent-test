package com.example.agenttest.mapper;

import com.example.agenttest.entity.BodyData;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface BodyDataMapper {

    void insert(BodyData bodyData);

    void batchInsert(@Param("list") List<BodyData> bodyDataList);

    void update(BodyData bodyData);

    void deleteById(@Param("id") Long id);

    BodyData findById(@Param("id") Long id);

    List<BodyData> findAll();

    List<BodyData> findByCategory(@Param("category") String category);

    List<BodyData> findByTimeRange(@Param("startTime") LocalDateTime startTime,
                                    @Param("endTime") LocalDateTime endTime);

    List<BodyData> findByCategoryAndTimeRange(@Param("category") String category,
                                               @Param("startTime") LocalDateTime startTime,
                                               @Param("endTime") LocalDateTime endTime);

    List<BodyData> findByKeyword(@Param("keyword") String keyword);
}
