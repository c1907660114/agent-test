package com.example.agenttest.mapper;

import com.example.agenttest.entity.Expense;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface ExpenseMapper {

    void insert(Expense expense);

    void update(Expense expense);

    void deleteById(@Param("id") Long id);

    Expense findById(@Param("id") Long id);

    List<Expense> findAll();

    List<Expense> findByDateRange(@Param("startDate") LocalDate startDate,
                                   @Param("endDate") LocalDate endDate);

    List<Expense> findByCategoryLevel1(@Param("categoryLevel1") String categoryLevel1);

    List<Expense> findByCategoryLevel2(@Param("categoryLevel1") String categoryLevel1,
                                       @Param("categoryLevel2") String categoryLevel2);
}
