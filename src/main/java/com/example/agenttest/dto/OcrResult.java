package com.example.agenttest.dto;

import lombok.Data;
import java.util.List;

/**
 * 阿里 Qwen-VL-OCR 提取后的原始文本封装
 */
@Data
public class OcrResult {
    private String imagePath;   // 图片路径
    private String rawText;     // OCR 提取的原始文字
    private boolean success;    // 是否成功
    private String error;       // 错误信息
}
