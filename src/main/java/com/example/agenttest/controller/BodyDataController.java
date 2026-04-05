package com.example.agenttest.controller;

import com.example.agenttest.dto.ParseRequest;
import com.example.agenttest.dto.ParseResponse;
import com.example.agenttest.entity.BodyData;
import com.example.agenttest.entity.BodyDataOperationLog;
import com.example.agenttest.mapper.BodyDataMapper;
import com.example.agenttest.mapper.BodyDataOperationLogMapper;
import com.example.agenttest.service.BodyDataService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/body-data")
public class BodyDataController {

    private final BodyDataMapper bodyDataMapper;
    private final BodyDataService bodyDataService;
    private final BodyDataOperationLogMapper operationLogMapper;

    public BodyDataController(
            BodyDataMapper bodyDataMapper,
            BodyDataService bodyDataService,
            BodyDataOperationLogMapper operationLogMapper) {
        this.bodyDataMapper = bodyDataMapper;
        this.bodyDataService = bodyDataService;
        this.operationLogMapper = operationLogMapper;
    }

    // ==================== 已有接口（保留） ====================

    @GetMapping
    public List<BodyData> findAll() {
        return bodyDataMapper.findAll();
    }

    @GetMapping("/{id}")
    public BodyData findById(@PathVariable Long id) {
        return bodyDataMapper.findById(id);
    }

    @GetMapping("/search")
    public List<BodyData> search(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) LocalDateTime startTime,
            @RequestParam(required = false) LocalDateTime endTime,
            @RequestParam(required = false) String keyword) {

        if (keyword != null && !keyword.isBlank()) {
            return bodyDataMapper.findByKeyword(keyword);
        }
        if (category != null && startTime != null && endTime != null) {
            return bodyDataMapper.findByCategoryAndTimeRange(category, startTime, endTime);
        }
        if (category != null) {
            return bodyDataMapper.findByCategory(category);
        }
        if (startTime != null && endTime != null) {
            return bodyDataMapper.findByTimeRange(startTime, endTime);
        }
        return bodyDataMapper.findAll();
    }

    @PostMapping
    public void insert(@RequestBody BodyData bodyData) {
        bodyDataMapper.insert(bodyData);
    }

    @PutMapping("/{id}")
    public void update(@PathVariable Long id, @RequestBody BodyData bodyData) {
        bodyData.setId(id);
        bodyDataMapper.update(bodyData);
    }

    @DeleteMapping("/{id}")
    public void deleteById(@PathVariable Long id) {
        bodyDataMapper.deleteById(id);
    }

    // ==================== 新增：解析接口 ====================

    /**
     * POST /api/body-data/parse
     * 触发增量解析（文本 + 图片）
     */
    @PostMapping("/parse")
    public ParseResponse parse(@RequestBody(required = false) ParseRequest request) {
        String dataRootPath = (request != null) ? request.getDataRootPath() : null;
        Boolean forceFull = (request != null && request.getForceFullParse() != null)
                ? request.getForceFullParse() : false;
        return bodyDataService.incrementalSync(dataRootPath, forceFull);
    }

    /**
     * GET /api/body-data/operation-log
     * 查询最新一条解析操作日志
     */
    @GetMapping("/operation-log")
    public BodyDataOperationLog getLatestOperationLog(
            @RequestParam(required = false, defaultValue = "INCREMENTAL_SYNC") String operationType) {
        return operationLogMapper.findTopByOperationTypeOrderByStartedAtDesc(operationType);
    }
}
