package com.example.agenttest.mapper;

import com.example.agenttest.entity.BodyDataOperationLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BodyDataOperationLogMapper {

    void insert(BodyDataOperationLog log);

    void update(BodyDataOperationLog log);

    BodyDataOperationLog findTopByOperationTypeOrderByStartedAtDesc(@Param("operationType") String operationType);

    BodyDataOperationLog findById(@Param("id") Long id);
}
