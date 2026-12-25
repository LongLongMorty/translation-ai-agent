-- =====================================================
-- 智能翻译助手 AI Agent 模块表结构
-- 执行顺序：01_create_tables.sql -> 02_init_data.sql -> 03_create_indexes.sql -> 04_agent_tables.sql
-- 说明：应用配置了 spring.jpa.hibernate.ddl-auto=update，启动时也会自动补齐缺失表；
--       本脚本用于手工初始化与 Docker Compose 首次启动。
-- =====================================================

SET NAMES utf8mb4;

-- =====================================================
-- 1. Agent 任务表
-- =====================================================
CREATE TABLE IF NOT EXISTS `agent_tasks` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '任务ID',
  `session_id` VARCHAR(64) NOT NULL COMMENT '会话ID（同一会话多轮任务共享）',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `title` VARCHAR(200) DEFAULT NULL COMMENT '任务标题',
  `prompt` LONGTEXT NOT NULL COMMENT '用户输入',
  `status` VARCHAR(20) NOT NULL DEFAULT 'RUNNING' COMMENT '任务状态：RUNNING/COMPLETED/FAILED',
  `plan_summary` TEXT COMMENT '规划摘要',
  `final_answer` LONGTEXT COMMENT '最终答复',
  `steps_count` INT NOT NULL DEFAULT 0 COMMENT '步骤数',
  `used_tools` VARCHAR(500) DEFAULT NULL COMMENT '使用过的工具（逗号分隔）',
  `model` VARCHAR(100) DEFAULT NULL COMMENT '使用的模型',
  `fallback` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否使用规则降级路径',
  `total_tokens` INT NOT NULL DEFAULT 0 COMMENT '总 token 数',
  `duration_ms` BIGINT DEFAULT NULL COMMENT '总耗时（毫秒）',
  `error_message` TEXT COMMENT '错误信息',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `completed_at` DATETIME DEFAULT NULL COMMENT '完成时间',
  PRIMARY KEY (`id`),
  KEY `idx_agent_tasks_user_created` (`user_id`, `created_at`),
  KEY `idx_agent_tasks_session` (`user_id`, `session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI Agent 任务表';

-- =====================================================
-- 2. Agent 步骤表
-- =====================================================
CREATE TABLE IF NOT EXISTS `agent_steps` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '步骤ID',
  `task_id` BIGINT NOT NULL COMMENT '所属任务ID',
  `step_order` INT NOT NULL COMMENT '步骤顺序（从 1 开始）',
  `step_type` VARCHAR(20) NOT NULL COMMENT '步骤类型：PLAN/TOOL_CALL/TOOL_RESULT/FINAL/ERROR',
  `tool_name` VARCHAR(100) DEFAULT NULL COMMENT '工具名称',
  `tool_input` LONGTEXT COMMENT '工具入参 JSON',
  `tool_output` LONGTEXT COMMENT '工具出参 JSON',
  `content` LONGTEXT COMMENT '文本内容（规划摘要/最终答复/错误信息）',
  `status` VARCHAR(20) NOT NULL DEFAULT 'SUCCESS' COMMENT '步骤状态：SUCCESS/FAILED',
  `duration_ms` BIGINT DEFAULT NULL COMMENT '步骤耗时（毫秒）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_agent_steps_task_order` (`task_id`, `step_order`),
  CONSTRAINT `fk_agent_steps_task_id` FOREIGN KEY (`task_id`) REFERENCES `agent_tasks` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI Agent 执行步骤表';
