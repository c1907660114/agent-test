package com.example.agenttest.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class BodyData {
    private Long id;
    private LocalDateTime recordTime;
    private String category;
    private BigDecimal value;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
