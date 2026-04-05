package com.example.agenttest.dto;

import lombok.Data;

/**
 * 手动触发解析的请求参数
 */
@Data
public class ParseRequest {
    /**
     * 身体数据根目录（桌面 body_data 文件夹路径）
     * 例如：C:\Users\10550\Desktop\body_data
     */
    private String dataRootPath;

    /**
     * 是否强制全量解析（忽略增量逻辑）
     */
    private Boolean forceFullParse = false;
}
