package com.example.agenttest.controller;

import com.example.agenttest.entity.Expense;
import com.example.agenttest.mapper.ExpenseMapper;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/expense")
public class ExpenseController {

    private final ExpenseMapper expenseMapper;

    public ExpenseController(ExpenseMapper expenseMapper) {
        this.expenseMapper = expenseMapper;
    }

    @GetMapping
    public List<Expense> findAll() {
        return expenseMapper.findAll();
    }

    @GetMapping("/{id}")
    public Expense findById(@PathVariable Long id) {
        return expenseMapper.findById(id);
    }

    @GetMapping("/search")
    public List<Expense> search(
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate,
            @RequestParam(required = false) String categoryLevel1,
            @RequestParam(required = false) String categoryLevel2) {

        if (startDate != null && endDate != null) {
            return expenseMapper.findByDateRange(startDate, endDate);
        }
        if (categoryLevel1 != null && categoryLevel2 != null) {
            return expenseMapper.findByCategoryLevel2(categoryLevel1, categoryLevel2);
        }
        if (categoryLevel1 != null) {
            return expenseMapper.findByCategoryLevel1(categoryLevel1);
        }
        return expenseMapper.findAll();
    }

    @PostMapping
    public void insert(@RequestBody Expense expense) {
        expenseMapper.insert(expense);
    }

    @PutMapping("/{id}")
    public void update(@PathVariable Long id, @RequestBody Expense expense) {
        expense.setId(id);
        expenseMapper.update(expense);
    }

    @DeleteMapping("/{id}")
    public void deleteById(@PathVariable Long id) {
        expenseMapper.deleteById(id);
    }
}
