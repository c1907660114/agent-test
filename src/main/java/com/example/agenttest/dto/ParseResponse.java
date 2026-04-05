package com.example.agenttest.dto;

import lombok.Data;
import java.util.List;

/**
 * 解析接口统一返回结构
 */
@Data
public class ParseResponse {
    private boolean success;
    private String message;
    private Integer textRecordsParsed;   // 文本解析新增记录数
    private Integer imageRecordsParsed;  // 图片解析新增记录数
    private Integer totalRecordsParsed;  // 本次总新增记录数
    private String lastProcessedDate;    // 截至处理到的日期 YYYYMMDD
    private List<String> processedFolders; // 本次处理的文件夹列表
    private List<String> errors;         // 错误列表
}
