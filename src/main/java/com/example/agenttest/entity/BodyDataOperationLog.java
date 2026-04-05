package com.example.agenttest.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class BodyDataOperationLog {
    private Long id;
    private String operationType;        // 操作类型：TEXT_PARSED/IMAGE_PARSED/INCREMENTAL_SYNC
    private String targetPath;            // 操作对应的文件/文件夹路径
    private String lastProcessedDate;     //截至处理到了哪个日期（格式YYYYMMDD）
    private String status;                // 状态：RUNNING/SUCCESS/FAILED/PARTIAL
    private Integer recordsCount;         // 本次处理新增的记录数
    private String errorMessage;          // 错误信息
    private LocalDateTime startedAt;      // 开始时间
    private LocalDateTime finishedAt;    // 结束时间
    private LocalDateTime createdAt;
}
