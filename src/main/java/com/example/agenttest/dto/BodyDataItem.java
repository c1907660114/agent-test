package com.example.agenttest.dto;

import lombok.Data;

/**
 * qwen3.6-plus 解析后返回的单个检查项
 */
@Data
public class BodyDataItem {
    private String checkNameCn;
    private String checkNameEn;
    private String category;
    private String value;
    private Integer valueType;      // 1纯数字 2纯文字 3比例
    private String unit;
    private Double refLower;
    private Double refUpper;
    private String refRange;
    private String negativeFactors;
    private String tags;
    private String checkTime;       // 格式：yyyy-MM-dd HH:mm:ss
    private Integer isAbnormal;     // 0正常 1偏高 2偏低 3异常
    private String remarks;
    private String sourceFile;  // 由 service 层填充
}
