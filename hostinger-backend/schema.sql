-- ApnoFix MySQL Database Schema for Hostinger Shared Hosting
-- Powered by ANKHIYA LOGISTIC NOKHRA

CREATE TABLE IF NOT EXISTS customers (
    id INT AUTO_INCREMENT PRIMARY KEY,
    phone VARCHAR(20) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    address TEXT NOT NULL,
    sim_verified TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS workers (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    category ENUM('ELECTRICIAN', 'PLUMBER', 'CCTV', 'ARCHITECT') NOT NULL,
    specialty VARCHAR(160) NOT NULL,
    village_area VARCHAR(160) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    experience_years INT NOT NULL DEFAULT 2,
    visit_charge_inr INT NOT NULL DEFAULT 150,
    availability ENUM('AVAILABLE', 'BUSY', 'OFFLINE') NOT NULL DEFAULT 'AVAILABLE',
    bio TEXT,
    rating DECIMAL(3,2) NOT NULL DEFAULT 5.00,
    review_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS reviews (
    id INT AUTO_INCREMENT PRIMARY KEY,
    worker_id INT NOT NULL,
    customer_name VARCHAR(120) NOT NULL,
    customer_phone VARCHAR(20) NOT NULL,
    rating INT NOT NULL,
    comment TEXT NOT NULL,
    is_visible TINYINT(1) NOT NULL DEFAULT 1,
    admin_reply VARCHAR(255) DEFAULT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reviews_worker FOREIGN KEY (worker_id) REFERENCES workers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS offers (
    id INT PRIMARY KEY DEFAULT 1,
    title VARCHAR(160) NOT NULL,
    subtitle VARCHAR(255) NOT NULL,
    promo_code VARCHAR(32) NOT NULL,
    discount_percent INT NOT NULL DEFAULT 20,
    max_discount_inr INT NOT NULL DEFAULT 100,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS bookings (
    id INT AUTO_INCREMENT PRIMARY KEY,
    customer_name VARCHAR(120) NOT NULL,
    customer_phone VARCHAR(20) NOT NULL,
    customer_address TEXT NOT NULL,
    worker_id INT NOT NULL,
    worker_name VARCHAR(120) NOT NULL,
    category VARCHAR(40) NOT NULL,
    problem_note TEXT NOT NULL,
    preferred_slot VARCHAR(80) NOT NULL,
    applied_offer_code VARCHAR(32) DEFAULT NULL,
    discount_inr INT NOT NULL DEFAULT 0,
    estimated_visit_inr INT NOT NULL DEFAULT 150,
    status ENUM('PENDING', 'DISPATCHED', 'COMPLETED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Hair Salon Workers (Owner creates Worker ID & Passcode; Worker controls slots, timing & rates)
CREATE TABLE IF NOT EXISTS salon_workers (
    id INT AUTO_INCREMENT PRIMARY KEY,
    worker_code VARCHAR(32) NOT NULL UNIQUE,
    passcode VARCHAR(32) NOT NULL,
    shop_name VARCHAR(160) NOT NULL,
    barber_name VARCHAR(120) NOT NULL,
    village_area VARCHAR(160) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    availability ENUM('AVAILABLE', 'BUSY', 'OFFLINE') NOT NULL DEFAULT 'AVAILABLE',
    open_start_minute INT NOT NULL DEFAULT 480,
    close_end_minute INT NOT NULL DEFAULT 1200,
    slot_duration_minutes INT NOT NULL DEFAULT 20,
    blocked_slot_keys TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS salon_services (
    id INT AUTO_INCREMENT PRIMARY KEY,
    salon_worker_id INT NOT NULL,
    name VARCHAR(120) NOT NULL,
    price_inr INT NOT NULL DEFAULT 60,
    duration_minutes INT NOT NULL DEFAULT 20,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    CONSTRAINT fk_salon_services_worker FOREIGN KEY (salon_worker_id) REFERENCES salon_workers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS salon_bookings (
    id INT AUTO_INCREMENT PRIMARY KEY,
    salon_worker_id INT NOT NULL,
    salon_worker_name VARCHAR(160) NOT NULL,
    salon_worker_phone VARCHAR(20) NOT NULL DEFAULT '',
    customer_name VARCHAR(120) NOT NULL,
    customer_phone VARCHAR(20) NOT NULL,
    customer_address TEXT NOT NULL,
    service_names TEXT NOT NULL,
    total_price_inr INT NOT NULL DEFAULT 60,
    date_key VARCHAR(16) NOT NULL,
    slot_start_minute INT NOT NULL,
    slot_label VARCHAR(40) NOT NULL,
    slot_epoch_millis BIGINT NOT NULL DEFAULT 0,
    duration_minutes INT NOT NULL DEFAULT 20,
    status ENUM('PENDING', 'DISPATCHED', 'COMPLETED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS alerts (
    id INT AUTO_INCREMENT PRIMARY KEY,
    target_role ENUM('ADMIN', 'CUSTOMER', 'TECHNICIAN', 'SALON_WORKER', 'SALON_REMINDER') NOT NULL,
    target_phone VARCHAR(20) DEFAULT NULL,
    title VARCHAR(160) NOT NULL,
    message TEXT NOT NULL,
    booking_id INT DEFAULT NULL,
    is_delivered TINYINT(1) NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS admin_settings (
    setting_key VARCHAR(64) PRIMARY KEY,
    setting_value TEXT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS admin_sessions (
    token_hash VARCHAR(64) PRIMARY KEY,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expires_at DATETIME NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS fcm_tokens (
    id INT AUTO_INCREMENT PRIMARY KEY,
    role ENUM('ADMIN', 'CUSTOMER', 'TECHNICIAN', 'SALON_WORKER', 'SALON_REMINDER') NOT NULL,
    phone VARCHAR(20) NOT NULL DEFAULT '',
    fcm_token VARCHAR(512) NOT NULL UNIQUE,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS app_visitors (
    visitor_key VARCHAR(64) PRIMARY KEY,
    phone VARCHAR(20) NOT NULL DEFAULT '',
    visit_count INT NOT NULL DEFAULT 1,
    first_seen_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_seen_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO offers (id, title, subtitle, promo_code, discount_percent, max_discount_inr, is_active)
VALUES
    (1, 'New Customer Welcome Offer', 'Get 20% OFF (up to Rs.100) on your first Electric or Plumbing visit!', 'APNOFIRST20', 20, 100, 1),
    (2, 'Salon Welcome Offer', 'Get 20% OFF (up to Rs.50) on your first Hair Salon 20-min slot!', 'SALONFIRST20', 20, 50, 1)
ON DUPLICATE KEY UPDATE id = id;
