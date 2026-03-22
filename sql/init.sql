-- 创建支出表
CREATE TABLE IF NOT EXISTS expense (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    date DATE NOT NULL COMMENT '支出日期',
    amount DECIMAL(10,2) NOT NULL COMMENT '支出金额',
    category_level1 VARCHAR(50) NOT NULL COMMENT '支出一级分类',
    category_level2 VARCHAR(50) NOT NULL COMMENT '支出二级分类',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
    INDEX idx_date (date),
    INDEX idx_category (category_level1, category_level2)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='支出记录表';

-- 创建身体数据表
CREATE TABLE IF NOT EXISTS body_data (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    record_time DATETIME NOT NULL COMMENT '记录时间',
    category VARCHAR(50) NOT NULL COMMENT '数据类别',
    value DECIMAL(10,2) NOT NULL COMMENT '参数值',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
    INDEX idx_record_time (record_time),
    INDEX idx_category (category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='身体数据记录表';
