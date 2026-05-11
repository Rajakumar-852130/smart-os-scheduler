-- phpMyAdmin → SQL tab → Run (database pehle select ho)
USE smart_os_scheduler_resource_manager;

CREATE TABLE IF NOT EXISTS processes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    burst_time INT NOT NULL,
    arrival_time INT NOT NULL,
    priority INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
