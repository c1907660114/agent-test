package com.example.agenttest.controller;

import com.example.agenttest.entity.BodyData;
import com.example.agenttest.mapper.BodyDataMapper;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/body-data")
public class BodyDataController {

    private final BodyDataMapper bodyDataMapper;

    public BodyDataController(BodyDataMapper bodyDataMapper) {
        this.bodyDataMapper = bodyDataMapper;
    }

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
            @RequestParam(required = false) LocalDateTime endTime) {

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
}
