package com.example.agenttest.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "body-data")
public class BodyDataConfig {

    /** 身体数据根目录路径 */
    private String dataRootPath;

    /** 阿里云 DashScope API Key */
    private String dashscopeApiKey;

    /** 阿里云 DashScope Base URL */
    private String dashscopeBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1";

    /** Qwen-VL-OCR 模型名 */
    private String ocrModel = "qwen-vl-ocr-latest";

    /** Qwen3.6-Plus 模型名 */
    private String plusModel = "qwen3.6-plus";

    /** 每个图片文件夹最多处理多少张图片（防误操作） */
    private Integer maxImagesPerFolder = 50;
}
