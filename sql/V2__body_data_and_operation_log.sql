-- ================================================================
-- V2__body_data_and_operation_log.sql
-- 身体数据表重构 + 操作日志表
-- ================================================================

-- 如果旧表存在则删除（因为结构完全变了）
DROP TABLE IF EXISTS body_data_operation_log;
DROP TABLE IF EXISTS body_data;

-- 创建身体数据表
CREATE TABLE body_data (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    check_name_cn VARCHAR(100) NOT NULL COMMENT '检查项中文名称',
    check_name_en VARCHAR(100) COMMENT '检查项英文名称/缩写',
    category VARCHAR(50) NOT NULL COMMENT '数据所属大类',
    value VARCHAR(100) NOT NULL COMMENT '检查项数值（数字/文字/比例，统一存字符串）',
    value_type TINYINT COMMENT '数值类型：1纯数字 2纯文字 3比例',
    unit VARCHAR(30) COMMENT '检查项单位',
    ref_lower DECIMAL(20,6) COMMENT '推荐参考正常下限',
    ref_upper DECIMAL(20,6) COMMENT '推荐参考正常上限',
    ref_range VARCHAR(50) COMMENT '参考区间原文（如"70-100"或"阴性"）',
    negative_factors TEXT COMMENT '负面影响因素（哪些行为/身体状况/器官功能不好会恶化）',
    tags VARCHAR(500) COMMENT '关联器官/生理功能标签，逗号分隔',
    check_time DATETIME NOT NULL COMMENT '检查时间（年月日时分秒）',
    source_type TINYINT COMMENT '数据来源：1文本文件 2图片报告',
    source_file VARCHAR(500) COMMENT '来源文件路径',
    is_abnormal TINYINT COMMENT '是否异常：0正常 1偏高 2偏低 3异常',
    remarks TEXT COMMENT '备注/模型补充说明',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
    INDEX idx_check_time (check_time),
    INDEX idx_category (category),
    INDEX idx_check_name_cn (check_name_cn),
    INDEX idx_tags (tags(100)),
    INDEX idx_source_type (source_type),
    INDEX idx_is_abnormal (is_abnormal)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='身体数据记录表';

-- 创建操作日志表
CREATE TABLE body_data_operation_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    operation_type VARCHAR(30) NOT NULL COMMENT '操作类型：TEXT_PARSED/IMAGE_PARSED/INCREMENTAL_SYNC',
    target_path VARCHAR(500) COMMENT '操作对应的文件/文件夹路径',
    last_processed_date VARCHAR(20) COMMENT '截至处理到了哪个日期（格式YYYYMMDD）',
    status VARCHAR(20) NOT NULL COMMENT '状态：RUNNING/SUCCESS/FAILED/PARTIAL',
    records_count INT DEFAULT 0 COMMENT '本次处理新增的记录数',
    error_message TEXT COMMENT '错误信息',
    started_at DATETIME NOT NULL COMMENT '开始时间',
    finished_at DATETIME COMMENT '结束时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_operation_type (operation_type),
    INDEX idx_status (status),
    INDEX idx_started_at (started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='身体数据解析操作日志表';
