-- 在任务19专用数据库执行；已有表不删除、不重建。时间按ISO文本保留纳秒。
CREATE TABLE IF NOT EXISTS campus_users (
  username VARBINARY(1024) PRIMARY KEY,
  password LONGTEXT NOT NULL,
  role LONGTEXT NOT NULL,
  register_time LONGTEXT NOT NULL,
  row_order INT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE IF NOT EXISTS campus_resources (
  resource_id VARBINARY(1024) PRIMARY KEY,
  name LONGTEXT NOT NULL,
  type LONGTEXT NOT NULL,
  status LONGTEXT NOT NULL,
  location LONGTEXT NOT NULL,
  row_order INT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE IF NOT EXISTS campus_reservations (
  record_id VARBINARY(1024) PRIMARY KEY,
  resource_id LONGTEXT NOT NULL,
  applicant LONGTEXT NOT NULL,
  apply_time LONGTEXT NOT NULL,
  start_time LONGTEXT NOT NULL,
  end_time LONGTEXT NOT NULL,
  status LONGTEXT NOT NULL,
  remark LONGTEXT NOT NULL,
  reject_reason LONGTEXT NOT NULL,
  audit_time LONGTEXT NOT NULL,
  row_order INT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

