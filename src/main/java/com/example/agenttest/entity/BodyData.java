package com.example.agenttest.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class BodyData {
    private Long id;
    private String checkNameCn;           // 检查项中文名称
    private String checkNameEn;           // 检查项英文名称/缩写
    private String category;              // 数据所属大类
    private String value;                 // 检查项数值（数字/文字/比例，统一存字符串）
    private Integer valueType;            // 数值类型：1纯数字 2纯文字 3比例
    private String unit;                  // 检查项单位
    private BigDecimal refLower;          // 推荐参考正常下限
    private BigDecimal refUpper;          // 推荐参考正常上限
    private String refRange;              // 参考区间原文
    private String negativeFactors;       // 负面影响因素
    private String tags;                  // 关联器官/生理功能标签，逗号分隔
    private LocalDateTime checkTime;      // 检查时间
    private Integer sourceType;           // 数据来源：1文本文件 2图片报告
    private String sourceFile;            // 来源文件路径
    private Integer isAbnormal;           // 是否异常：0正常 1偏高 2偏低 3异常
    private String remarks;               // 备注/模型补充说明
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
