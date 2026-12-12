CREATE DATABASE IF NOT EXISTS edu_platform
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE edu_platform;

-- 1. Пользователи (student / admin)
CREATE TABLE IF NOT EXISTS users (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(150) NOT NULL,
    university VARCHAR(150) NOT NULL,
    faculty VARCHAR(150) NOT NULL,
    group_name VARCHAR(60) NOT NULL,
    course TINYINT UNSIGNED NOT NULL,
    email VARCHAR(190) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role ENUM('student', 'admin') NOT NULL DEFAULT 'student',
    is_blocked TINYINT(1) NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_users_univ_group (university, group_name),
    INDEX idx_users_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Токены авторизации
CREATE TABLE IF NOT EXISTS user_tokens (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id INT UNSIGNED NOT NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expires_at DATETIME NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tokens_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_tokens_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Расписание занятий
CREATE TABLE IF NOT EXISTS schedules (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    university VARCHAR(150) NOT NULL,
    faculty VARCHAR(150) NOT NULL,
    group_name VARCHAR(60) NOT NULL,
    day_of_week TINYINT UNSIGNED NOT NULL COMMENT '1=Пн .. 7=Вс',
    pair_number TINYINT UNSIGNED NOT NULL COMMENT 'Номер пары 1..8',
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    subject VARCHAR(180) NOT NULL,
    teacher_name VARCHAR(150) NOT NULL,
    room VARCHAR(60) NOT NULL,
    lesson_type ENUM('lecture', 'practice', 'lab', 'seminar') NOT NULL DEFAULT 'lecture',
    week_type ENUM('all', 'odd', 'even') NOT NULL DEFAULT 'all',
    created_by INT UNSIGNED NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_schedule_creator FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_schedule_lookup (university, group_name, day_of_week, pair_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Учебные материалы
CREATE TABLE IF NOT EXISTS materials (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    material_author VARCHAR(150) NOT NULL,
    uploader_id INT UNSIGNED NOT NULL,
    university VARCHAR(150) NOT NULL,
    direction VARCHAR(150) NOT NULL COMMENT 'Направление / тема',
    file_type VARCHAR(16) NOT NULL COMMENT 'pdf, docx, pptx, zip',
    original_filename VARCHAR(255) NOT NULL,
    stored_filename VARCHAR(255) NOT NULL,
    file_size INT UNSIGNED NOT NULL,
    avg_rating DECIMAL(3,2) NOT NULL DEFAULT 0.00,
    ratings_count INT UNSIGNED NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_materials_uploader FOREIGN KEY (uploader_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_materials_univ_dir (university, direction),
    INDEX idx_materials_type (file_type),
    INDEX idx_materials_rating (avg_rating DESC, ratings_count DESC),
    INDEX idx_materials_created (created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Оценки материалов
CREATE TABLE IF NOT EXISTS material_ratings (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    material_id INT UNSIGNED NOT NULL,
    user_id INT UNSIGNED NOT NULL,
    rating TINYINT UNSIGNED NOT NULL CHECK (rating BETWEEN 1 AND 5),
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_material_user (material_id, user_id),
    CONSTRAINT fk_ratings_material FOREIGN KEY (material_id) REFERENCES materials(id) ON DELETE CASCADE,
    CONSTRAINT fk_ratings_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Отзывы
CREATE TABLE IF NOT EXISTS reviews (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id INT UNSIGNED NOT NULL,
    target_type ENUM('university', 'teacher') NOT NULL,
    university VARCHAR(150) NOT NULL,
    teacher_name VARCHAR(150) NULL,
    rating TINYINT UNSIGNED NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_reviews_target (target_type, university, teacher_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Жалобы
CREATE TABLE IF NOT EXISTS reports (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    reporter_id INT UNSIGNED NOT NULL,
    target_type ENUM('material', 'user') NOT NULL,
    target_id INT UNSIGNED NOT NULL,
    reason ENUM('spam', 'plagiarism', 'inappropriate', 'wrong_info', 'abuse', 'other') NOT NULL,
    comment TEXT NOT NULL,
    status ENUM('pending', 'resolved', 'rejected') NOT NULL DEFAULT 'pending',
    admin_note VARCHAR(500) NULL,
    reviewed_by INT UNSIGNED NULL,
    reviewed_at DATETIME NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_reports_reviewer FOREIGN KEY (reviewed_by) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_reports_status (status, created_at DESC),
    INDEX idx_reports_target (target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Начальный аккаунт администратора (пароль: Admin12345!)
INSERT INTO users (full_name, university, faculty, group_name, course, email, password_hash, role)
SELECT
    'Системный Администратор',
    'МГТУ им. Баумана',
    'Администрация',
    'ADMIN-01',
    1,
    'admin@unihelper.local',
    '$2y$12$vl1oW01WzBW53yYPt8FPI.J3LP9OMAoWE3tWaDaWqQGtT5hYcLGR6',
    'admin'
WHERE NOT EXISTS (
    SELECT 1 FROM users WHERE email = 'admin@unihelper.local'
);