package com.example.agenttest.service;

import com.example.agenttest.config.BodyDataConfig;
import com.example.agenttest.dto.*;
import com.example.agenttest.entity.BodyData;
import com.example.agenttest.entity.BodyDataOperationLog;
import com.example.agenttest.mapper.BodyDataMapper;
import com.example.agenttest.mapper.BodyDataOperationLogMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;

@Slf4j
@Service
public class BodyDataService {

    private final BodyDataMapper bodyDataMapper;
    private final BodyDataOperationLogMapper operationLogMapper;
    private final BodyDataAiService aiService;
    private final BodyDataConfig config;
    private final ObjectMapper objectMapper;

    // 操作类型常量
    private static final String OP_TYPE_TEXT = "TEXT_PARSED";
    private static final String OP_TYPE_IMAGE = "IMAGE_PARSED";
    private static final String OP_TYPE_SYNC = "INCREMENTAL_SYNC";

    // 状态常量
    private static final String STATUS_RUNNING = "RUNNING";
    private static final String STATUS_SUCCESS = "SUCCESS";
    private static final String STATUS_FAILED = "FAILED";
    private static final String STATUS_PARTIAL = "PARTIAL";

    // 文件夹名日期格式：YYMMDD
    private static final Pattern FOLDER_DATE_PATTERN = Pattern.compile("^(\\d{6})$");
    private static final DateTimeFormatter FOLDER_DATE_FMT = DateTimeFormatter.ofPattern("yyMMdd");
    private static final DateTimeFormatter CHECK_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public BodyDataService(
            BodyDataMapper bodyDataMapper,
            BodyDataOperationLogMapper operationLogMapper,
            BodyDataAiService aiService,
            BodyDataConfig config,
            ObjectMapper objectMapper) {
        this.bodyDataMapper = bodyDataMapper;
        this.operationLogMapper = operationLogMapper;
        this.aiService = aiService;
        this.config = config;
        this.objectMapper = objectMapper;
    }

    // ==================== 对外接口：增量同步 ====================

    @Transactional
    public ParseResponse incrementalSync(String dataRootPath, boolean forceFull) {
        ParseResponse resp = new ParseResponse();
        resp.setSuccess(true);
        resp.setErrors(new ArrayList<>());
        resp.setProcessedFolders(new ArrayList<>());

        // 1. 确定数据根目录
        String root = (dataRootPath != null && !dataRootPath.isBlank())
                ? dataRootPath.trim()
                : config.getDataRootPath();

        if (root == null || root.isBlank()) {
            resp.setSuccess(false);
            resp.setMessage("未配置身体数据目录，请传入 dataRootPath 或在配置中设置 body-data.data-root-path");
            return resp;
        }

        Path rootPath = Paths.get(root);
        if (!Files.exists(rootPath) || !Files.isDirectory(rootPath)) {
            resp.setSuccess(false);
            resp.setMessage("数据目录不存在或不是目录：" + root);
            return resp;
        }

        // 2. 获取增量起点
        String lastDate = null;
        if (!forceFull) {
            BodyDataOperationLog lastLog = operationLogMapper
                    .findTopByOperationTypeOrderByStartedAtDesc(OP_TYPE_SYNC);
            if (lastLog != null && lastLog.getLastProcessedDate() != null) {
                lastDate = lastLog.getLastProcessedDate();
            }
        }

        log.info("[BodyDataSync] 数据目录: {}, 增量起点: {}, 强制全量: {}", root, lastDate, forceFull);

        // 3. 扫描 picture 子文件夹
        Path picturePath = rootPath.resolve("picture");
        List<String> toProcessFolders = new ArrayList<>();

        if (Files.exists(picturePath) && Files.isDirectory(picturePath)) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(picturePath)) {
                for (Path entry : stream) {
                    if (!Files.isDirectory(entry)) continue;
                    String folderName = entry.getFileName().toString();
                    Matcher m = FOLDER_DATE_PATTERN.matcher(folderName);
                    if (!m.matches()) continue;

                    // 增量过滤：只处理 > lastDate 的文件夹
                    if (!forceFull && lastDate != null && folderName.compareTo(lastDate) <= 0) {
                        continue;
                    }
                    toProcessFolders.add(folderName);
                }
            } catch (IOException e) {
                log.error("扫描 picture 目录失败: {}", e.getMessage());
            }
        }

        Collections.sort(toProcessFolders);
        resp.setProcessedFolders(toProcessFolders);

        // 4. 解析文本文件
        int textCount = parseTextFile(rootPath, lastDate, forceFull, resp);

        // 5. 解析图片文件夹
        int imageCount = 0;
        for (String folderName : toProcessFolders) {
            Path folder = picturePath.resolve(folderName);
            int count = parseImageFolder(folder, folderName, resp);
            imageCount += count;
        }

        // 6. 记录操作日志
        String latestFolder = toProcessFolders.isEmpty() ? lastDate : toProcessFolders.get(toProcessFolders.size() - 1);
        BodyDataOperationLog logEntry = new BodyDataOperationLog();
        logEntry.setOperationType(OP_TYPE_SYNC);
        logEntry.setTargetPath(root);
        logEntry.setLastProcessedDate(latestFolder);
        logEntry.setStatus(resp.getErrors().isEmpty() ? STATUS_SUCCESS : STATUS_PARTIAL);
        logEntry.setRecordsCount(textCount + imageCount);
        logEntry.setStartedAt(LocalDateTime.now());
        logEntry.setFinishedAt(LocalDateTime.now());
        operationLogMapper.insert(logEntry);

        resp.setTextRecordsParsed(textCount);
        resp.setImageRecordsParsed(imageCount);
        resp.setTotalRecordsParsed(textCount + imageCount);
        resp.setLastProcessedDate(latestFolder);
        resp.setMessage(String.format("解析完成，文本%d条，图片%d条，合计%d条",
                textCount, imageCount, textCount + imageCount));

        return resp;
    }

    // ==================== 解析文本文件 ====================

    private int parseTextFile(Path rootPath, String lastDate, boolean forceFull, ParseResponse resp) {
        Path textFile = rootPath.resolve("text.txt");
        if (!Files.exists(textFile)) {
            log.info("[TextParse] text.txt 不存在，跳过");
            return 0;
        }

        try {
            List<String> lines = Files.readAllLines(textFile, StandardCharsets.UTF_8);
            List<BodyData> toInsert = new ArrayList<>();

            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // 格式：某年某月某天,检查项,数值+单位
                // 例如：2026-03-07,血红蛋白,14.5 g/dL
                try {
                    BodyData bd = parseTextLine(line);
                    if (bd != null) {
                        bd.setSourceType(1); // 文本来源
                        String dateStr = bd.getCheckTime().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
                        if (!forceFull && lastDate != null && dateStr.compareTo(lastDate) <= 0) {
                            continue; // 增量跳过
                        }
                        toInsert.add(bd);
                    }
                } catch (Exception e) {
                    log.warn("[TextParse] 解析行失败: {} → {}", line, e.getMessage());
                    resp.getErrors().add("文本解析失败: " + line + " → " + e.getMessage());
                }
            }

            if (!toInsert.isEmpty()) {
                bodyDataMapper.batchInsert(toInsert);
                log.info("[TextParse] 写入 {} 条记录", toInsert.size());

                // 记录文本解析日志
                BodyDataOperationLog textLog = new BodyDataOperationLog();
                textLog.setOperationType(OP_TYPE_TEXT);
                textLog.setTargetPath(textFile.toString());
                textLog.setLastProcessedDate(lastDate);
                textLog.setStatus(STATUS_SUCCESS);
                textLog.setRecordsCount(toInsert.size());
                textLog.setStartedAt(LocalDateTime.now());
                textLog.setFinishedAt(LocalDateTime.now());
                operationLogMapper.insert(textLog);
            }

            return toInsert.size();

        } catch (IOException e) {
            log.error("[TextParse] 读取 text.txt 失败: {}", e.getMessage());
            resp.getErrors().add("读取 text.txt 失败: " + e.getMessage());
            return 0;
        }
    }

    private BodyData parseTextLine(String line) {
        // 支持多种分隔符：逗号、空格、tab
        String[] parts = line.split("[,\t]+");
        if (parts.length < 3) {
            // 尝试用空格分割（数值和单位之间可能有空格）
            parts = line.split("\\s+");
        }
        if (parts.length < 3) {
            throw new IllegalArgumentException("格式不对，需要：日期,检查项,数值+单位");
        }

        BodyData bd = new BodyData();
        bd.setCheckTime(LocalDateTime.parse(parts[0].trim() + " 00:00:00",
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        // 检查项可能在第二部分或前两部分合并
        String valuePart = parts[parts.length - 1].trim();
        // 提取单位（从数值部分末尾提取）
        String value = extractValueAndUnit(valuePart);

        bd.setValue(value);
        bd.setValueType(determineValueType(value));
        bd.setUnit(extractUnit(valuePart));

        // 检查项名称 = 除了第一部分（日期）和最后一部分（数值+单位）之外的所有部分
        StringBuilder nameBuilder = new StringBuilder();
        for (int i = 1; i < parts.length - 1; i++) {
            if (i > 1) nameBuilder.append(" ");
            nameBuilder.append(parts[i].trim());
        }
        bd.setCheckNameCn(nameBuilder.toString().trim());
        bd.setCategory(inferCategory(bd.getCheckNameCn()));
        bd.setCheckTime(LocalDateTime.now()); // 文本没有精确时间用当前时间
        bd.setSourceType(1);

        return bd;
    }

    private String extractValueAndUnit(String part) {
        // 去掉数字末尾的单位
        Matcher m = Pattern.compile("^([0-9a-zA-Z./<>≤≥~\\-–]+)(.*)$").matcher(part.trim());
        if (m.matches()) {
            String val = m.group(1).trim();
            // 去掉单位部分保留数值
            return val;
        }
        return part.trim();
    }

    private String extractUnit(String part) {
        Matcher m = Pattern.compile("^([0-9a-zA-Z./<>≤≥~\\-–]+)\\s*([a-zA-Z%（）()（）/]+.*)$").matcher(part.trim());
        if (m.matches()) {
            return m.group(2).trim();
        }
        return null;
    }

    private int determineValueType(String value) {
        if (value == null || value.isBlank()) return 2;
        if (value.matches(".*[<>≤≥~].*")) return 1; // 带比较符号的视为数字
        if (value.matches("\\d+\\.?\\d*\\s*/\\s*\\d+\\.?\\d*")) return 3; // 比例
        if (value.matches("\\d+\\.?\\d*")) return 1; // 纯数字
        return 2;
    }

    // ==================== 解析图片文件夹 ====================

    private int parseImageFolder(Path folderPath, String folderName, ParseResponse resp) {
        if (!Files.exists(folderPath) || !Files.isDirectory(folderPath)) return 0;

        int count = 0;
        String checkDate = folderNameToDate(folderName); // 格式：yyyy-MM-dd

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folderPath)) {
            for (Path imageFile : stream) {
                String ext = imageFile.getFileName().toString().toLowerCase();
                if (!ext.endsWith(".png") && !ext.endsWith(".jpg") &&
                        !ext.endsWith(".jpeg") && !ext.endsWith(".webp")) {
                    continue;
                }

                // 限制每文件夹处理数量
                if (count >= config.getMaxImagesPerFolder()) {
                    log.warn("[ImageParse] 文件夹 {} 超过最大图片数限制 {}，跳过剩余图片",
                            folderName, config.getMaxImagesPerFolder());
                    break;
                }

                try {
                    // 步骤1：OCR 提取文字
                    OcrResult ocrResult = aiService.extractTextFromImage(imageFile.toString());
                    if (!ocrResult.isSuccess()) {
                        resp.getErrors().add("OCR失败 [" + imageFile.getFileName() + "]: " + ocrResult.getError());
                        continue;
                    }

                    // 步骤2：AI 解析补全字段
                    String checkTime = checkDate + " 00:00:00";
                    List<BodyDataItem> items = aiService.parseAndComplete(
                            ocrResult.getRawText(), checkTime, imageFile.toString());

                    // 步骤3：转换并批量写入
                    List<BodyData> records = convertToBodyData(items, 2); // sourceType=2图片
                    if (!records.isEmpty()) {
                        bodyDataMapper.batchInsert(records);
                        count += records.size();
                        log.info("[ImageParse] {} → {} 条记录", imageFile.getFileName(), records.size());
                    }

                } catch (Exception e) {
                    log.error("[ImageParse] 处理图片 {} 失败: {}", imageFile, e.getMessage());
                    resp.getErrors().add("处理图片失败 [" + imageFile.getFileName() + "]: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            log.error("[ImageParse] 读取文件夹 {} 失败: {}", folderName, e.getMessage());
            resp.getErrors().add("读取文件夹失败: " + folderName);
        }

        // 记录图片解析日志
        if (count > 0) {
            BodyDataOperationLog imgLog = new BodyDataOperationLog();
            imgLog.setOperationType(OP_TYPE_IMAGE);
            imgLog.setTargetPath(folderPath.toString());
            imgLog.setLastProcessedDate(folderName);
            imgLog.setStatus(STATUS_SUCCESS);
            imgLog.setRecordsCount(count);
            imgLog.setStartedAt(LocalDateTime.now());
            imgLog.setFinishedAt(LocalDateTime.now());
            operationLogMapper.insert(imgLog);
        }

        return count;
    }

    // ==================== 工具方法 ====================

    private String folderNameToDate(String folderName) {
        // folderName: 260307 → 2026-03-07
        try {
            return "20" + folderName.substring(0, 2) + "-" +
                    folderName.substring(2, 4) + "-" +
                    folderName.substring(4, 6);
        } catch (Exception e) {
            return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        }
    }

    private String inferCategory(String checkName) {
        // 根据检查项名称推断大类
        String cn = checkName.toLowerCase();
        if (cn.contains("血常规") || cn.contains("血红蛋白") || cn.contains("白细胞") ||
                cn.contains("血小板") || cn.contains("红细胞") || cn.contains("淋巴细胞"))
            return "血常规";
        if (cn.contains("肝功能") || cn.contains("谷丙") || cn.contains("谷草") ||
                cn.contains("胆红素") || cn.contains("白蛋白"))
            return "肝功能";
        if (cn.contains("肾功能") || cn.contains("肌酐") || cn.contains("尿素氮") ||
                cn.contains("尿酸"))
            return "肾功能";
        if (cn.contains("血脂") || cn.contains("胆固醇") || cn.contains("甘油三酯") ||
                cn.contains("低密度") || cn.contains("高密度"))
            return "血脂";
        if (cn.contains("血压") || cn.contains("收缩压") || cn.contains("舒张压"))
            return "血压";
        if (cn.contains("血糖") || cn.contains("糖化") || cn.contains("空腹血糖"))
            return "血糖";
        if (cn.contains("尿常规") || cn.contains("尿蛋白") || cn.contains("尿糖"))
            return "尿常规";
        if (cn.contains("甲状腺") || cn.contains("TSH") || cn.contains("T3") || cn.contains("T4"))
            return "甲状腺";
        return "其他";
    }

    private List<BodyData> convertToBodyData(List<BodyDataItem> items, int sourceType) {
        List<BodyData> records = new ArrayList<>();
        for (BodyDataItem item : items) {
            BodyData bd = new BodyData();
            bd.setCheckNameCn(item.getCheckNameCn());
            bd.setCheckNameEn(item.getCheckNameEn());
            bd.setCategory(item.getCategory());
            bd.setValue(item.getValue());
            bd.setValueType(item.getValueType());
            bd.setUnit(item.getUnit());
            if (item.getRefLower() != null) bd.setRefLower(BigDecimal.valueOf(item.getRefLower()));
            if (item.getRefUpper() != null) bd.setRefUpper(BigDecimal.valueOf(item.getRefUpper()));
            bd.setRefRange(item.getRefRange());
            bd.setNegativeFactors(item.getNegativeFactors());
            bd.setTags(item.getTags());
            if (item.getCheckTime() != null) {
                try {
                    bd.setCheckTime(LocalDateTime.parse(item.getCheckTime(), CHECK_TIME_FMT));
                } catch (Exception e) {
                    bd.setCheckTime(LocalDateTime.now());
                }
            } else {
                bd.setCheckTime(LocalDateTime.now());
            }
            bd.setSourceType(sourceType);
            bd.setSourceFile(item.getSourceFile());
            bd.setIsAbnormal(item.getIsAbnormal());
            bd.setRemarks(item.getRemarks());
            records.add(bd);
        }
        return records;
    }
}
