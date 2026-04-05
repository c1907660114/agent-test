package com.example.agenttest.service;

import com.example.agenttest.config.BodyDataConfig;
import com.example.agenttest.dto.BodyDataItem;
import com.example.agenttest.dto.OcrResult;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 负责调用阿里 Qwen 模型：
 * 1. qwen-vl-ocr-latest 提取图片文字
 * 2. qwen3.6-plus 解析并补全字段
 */
@Slf4j
@Service
public class BodyDataAiService {

    private final BodyDataConfig config;
    private final ObjectMapper objectMapper;

    public BodyDataAiService(BodyDataConfig config, ObjectMapper objectMapper) {
        this.config = config;
        this.objectMapper = objectMapper;
    }

    // ==================== 步骤1：OCR 提取图片文字 ====================

    /**
     * 调用 qwen-vl-ocr-latest 提取图片中的文字
     */
    public OcrResult extractTextFromImage(String imagePath) {
        OcrResult result = new OcrResult();
        result.setImagePath(imagePath);

        try {
            URL url = new URL(config.getDashscopeBaseUrl() + "/chat/completions");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Authorization", "Bearer " + config.getDashscopeApiKey());
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);

            // 构建多模态消息：一张图片 + 文字指令
            String requestBody = buildOcrRequestBody(imagePath);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(requestBody.getBytes(StandardCharsets.UTF_8));
            }

            int responseCode = conn.getResponseCode();
            StringBuilder response = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(
                            responseCode >= 400 ? conn.getErrorStream() : conn.getInputStream(),
                            StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    response.append(line);
                }
            }

            if (responseCode != 200) {
                result.setSuccess(false);
                result.setError("HTTP " + responseCode + ": " + response);
                return result;
            }

            String rawText = parseOcrResponse(response.toString());
            result.setSuccess(true);
            result.setRawText(rawText);
            log.info("[OCR] 图片 {} 提取完成，文字长度: {}", imagePath, rawText.length());

        } catch (Exception e) {
            log.error("[OCR] 图片 {} 提取失败: {}", imagePath, e.getMessage());
            result.setSuccess(false);
            result.setError(e.getMessage());
        }

        return result;
    }

    private String buildOcrRequestBody(String imagePath) throws IOException {
        // 将本地图片转成 base64
        String base64Image = imageToBase64(imagePath);
        String ext = imagePath.substring(imagePath.lastIndexOf('.') + 1).toLowerCase();
        String mimeType = switch (ext) {
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "webp" -> "image/webp";
            default -> "image/jpeg";
        };

        Map<String, Object> body = new HashMap<>();
        body.put("model", config.getOcrModel());

        List<Map<String, Object>> messages = new ArrayList<>();

        // 用户消息：图片 + 指令
        Map<String, Object> userMsg = new HashMap<>();
        userMsg.put("role", "user");

        List<Map<String, Object>> content = new ArrayList<>();

        // 图片内容块
        Map<String, Object> imageBlock = new HashMap<>();
        imageBlock.put("type", "image_url");
        Map<String, Object> imageUrl = new HashMap<>();
        imageUrl.put("url", "data:" + mimeType + ";base64," + base64Image);
        imageBlock.put("image_url", imageUrl);
        content.add(imageBlock);

        // 文字指令
        Map<String, Object> textBlock = new HashMap<>();
        textBlock.put("type", "text");
        textBlock.put("text", "请提取这张图片中的所有文字内容，保持原有格式和结构，不要遗漏任何数字、符号、单位。");
        content.add(textBlock);

        userMsg.put("content", content);
        messages.add(userMsg);
        body.put("messages", messages);

        return objectMapper.writeValueAsString(body);
    }

    private String parseOcrResponse(String jsonResponse) {
        try {
            Map<String, Object> resp = objectMapper.readValue(jsonResponse,
                    new TypeReference<Map<String, Object>>() {});
            List<Map<String, Object>> choices = (List<Map<String, Object>>) resp.get("choices");
            if (choices == null || choices.isEmpty()) return "";

            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            return (String) message.get("content");
        } catch (Exception e) {
            log.error("解析 OCR 响应失败: {}", e.getMessage());
            return "";
        }
    }

    // ==================== 步骤2：qwen3.6-plus 解析并补全字段 ====================

    /**
     * 调用 qwen3.6-plus 解析 OCR 提取的文字，补全所有字段
     * @param rawText       OCR 原始文字
     * @param checkTime     检查时间（来自文件夹名）
     * @param sourceFile    来源文件路径
     * @return 解析后的检查项列表
     */
    public List<BodyDataItem> parseAndComplete(String rawText, String checkTime, String sourceFile) {
        List<BodyDataItem> items = new ArrayList<>();

        try {
            String prompt = buildParsePrompt(rawText, checkTime);

            String response = callQwenPlus(prompt);

            items = parsePlusResponse(response);

            // 补充 sourceFile
            for (BodyDataItem item : items) {
                item.setSourceFile(sourceFile);
            }

            log.info("[AI解析] 原始文字 {} chars → {} 条检查项", rawText.length(), items.size());

        } catch (Exception e) {
            log.error("[AI解析] 解析失败: {}", e.getMessage());
        }

        return items;
    }

    private String buildParsePrompt(String rawText, String checkTime) {
        return """
                你是一个专业的医学检验数据解析助手。你的任务是从OCR提取的体检报告文字中，解析出每一条检查项记录，并补全其所有字段。

                ## 检查项完整字段说明（每一条记录都要包含以下所有字段）：
                1. checkNameCn    - 检查项中文名称（必须，如"血常规"下的具体项目"血红蛋白"）
                2. checkNameEn    - 检查项英文名称或缩写（如果没有则填null）
                3. category       - 数据所属大类（如"血常规"、"肝功能"、"血脂"、"尿常规"、"血压"等）
                4. value          - 检查项数值（可能是纯数字、纯文字、或者比例如"120/80"，都作为字符串填入）
                5. valueType      - 数值类型：1=纯数字 2=纯文字 3=比例
                6. unit           - 单位（如"g/L"、"mmol/L"、"次/分"等，没有则填null）
                7. refLower       - 推荐参考正常下限（数字，没有则填null）
                8. refUpper       - 推荐参考正常上限（数字，没有则填null）
                9. refRange       - 参考区间原文（如"3.5-9.5"或"阴性"，直接填原文）
                10. negativeFactors - 哪些行为/身体状况/器官功能不好会恶化这个结果（自己推理补充，50字以内）
                11. tags          - 与哪些器官、生理功能关联（推理补充，用逗号分隔，如"肾脏,泌尿系统,血压"）
                12. checkTime     - 检查时间，格式 yyyy-MM-dd HH:mm:ss，来源：%s（如果不是精确时间，秒填00）
                13. isAbnormal    - 是否异常：0=正常 1=偏高 2=偏低 3=异常（根据数值和参考范围综合判断）
                14. remarks       - 备注/补充说明（可选，没有则填null）

                ## OCR提取的原始文字：
                %s

                ## 输出要求：
                1. 必须严格返回JSON数组，不要包含任何解释性文字、markdown代码块标记或前言后语
                2. 数组中每个对象都要包含上述所有14个字段，不能遗漏
                3. 如果原始文字中没有某个字段的值（如单位、参考范围），则根据医学常识合理推断填入；如果完全无法推断则填null
                4. valueType判断规则：纯数字→1，纯文字→2，比例格式（如"120/80"或"3:1"）→3
                5. 如果是比例格式，refLower和refUpper应对应比例中的两个数字（如分母和分子）
                6. negativeFactors和tags请根据检查项名称自行推理补充，这是为了后续分析健康趋势用的
                7. 对于复合报告（如"血常规"包含多项），请将每一项单独拆成一条记录
                8. JSON数组可以直接被Java的com.fasterxml.jackson反序列化

                直接返回JSON数组，不要有其他内容。
                """.formatted(checkTime, rawText);
    }

    private String callQwenPlus(String prompt) throws IOException {
        URL url = new URL(config.getDashscopeBaseUrl() + "/chat/completions");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Authorization", "Bearer " + config.getDashscopeApiKey());
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setDoOutput(true);

        Map<String, Object> body = new HashMap<>();
        body.put("model", config.getPlusModel());

        List<Map<String, Object>> messages = new ArrayList<>();
        Map<String, Object> systemMsg = new HashMap<>();
        systemMsg.put("role", "system");
        systemMsg.put("content", "你是一个专业的医学检验数据解析助手。严格按要求输出JSON数组，不要输出任何其他内容。");
        messages.add(systemMsg);

        Map<String, Object> userMsg = new HashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", prompt);
        messages.add(userMsg);

        body.put("messages", messages);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(objectMapper.writeValueAsBytes(body));
        }

        int responseCode = conn.getResponseCode();
        StringBuilder response = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(
                        responseCode >= 400 ? conn.getErrorStream() : conn.getInputStream(),
                        StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                response.append(line);
            }
        }

        if (responseCode != 200) {
            throw new IOException("HTTP " + responseCode + ": " + response);
        }

        return parsePlusRawResponse(response.toString());
    }

    private String parsePlusRawResponse(String jsonResponse) throws IOException {
        Map<String, Object> resp = objectMapper.readValue(jsonResponse,
                new TypeReference<Map<String, Object>>() {});
        List<Map<String, Object>> choices = (List<Map<String, Object>>) resp.get("choices");
        if (choices == null || choices.isEmpty()) {
            throw new IOException("Empty choices in response");
        }
        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
        return (String) message.get("content");
    }

    private List<BodyDataItem> parsePlusResponse(String response) {
        try {
            // 去掉可能的 markdown 代码块标记
            String trimmed = response.trim();
            if (trimmed.startsWith("```json")) {
                trimmed = trimmed.substring(7);
            } else if (trimmed.startsWith("```")) {
                trimmed = trimmed.substring(3);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
            trimmed = trimmed.trim();

            return objectMapper.readValue(trimmed, new TypeReference<List<BodyDataItem>>() {});
        } catch (Exception e) {
            log.error("[AI解析] JSON解析失败: {}，原始响应: {}", e.getMessage(),
                    response.length() > 500 ? response.substring(0, 500) : response);
            return Collections.emptyList();
        }
    }

    // ==================== 工具方法 ====================

    private String imageToBase64(String imagePath) throws IOException {
        try (InputStream is = new FileInputStream(imagePath)) {
            byte[] bytes = is.readAllBytes();
            return Base64.getEncoder().encodeToString(bytes);
        }
    }
}
