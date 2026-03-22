package com.example.agenttest.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class Expense {
    private Long id;
    private LocalDate date;
    private BigDecimal amount;
    private String categoryLevel1;
    private String categoryLevel2;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
