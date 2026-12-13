<?php
/**
 * ApnoFix REST API for Hostinger PHP + MySQL
 * Powered by ANKHIYA LOGISTIC NOKHRA
 */

declare(strict_types=1);
require_once __DIR__ . '/config.php';

if (empty($_SERVER['HTTP_AUTHORIZATION'])) {
    if (!empty($_SERVER['REDIRECT_HTTP_AUTHORIZATION'])) {
        $_SERVER['HTTP_AUTHORIZATION'] = $_SERVER['REDIRECT_HTTP_AUTHORIZATION'];
    } elseif (function_exists('getallheaders')) {
        foreach (getallheaders() as $headerName => $headerValue) {
            if (strcasecmp((string) $headerName, 'Authorization') === 0 && !empty($headerValue)) {
                $_SERVER['HTTP_AUTHORIZATION'] = $headerValue;
                break;
            }
        }
    }
}

const OWNER_REQUIRED_SIM_LAST10 = '6367163229';

function normalizePhone10(string $raw): string {
    $digits = preg_replace('/[^0-9]/', '', $raw) ?? '';
    return strlen($digits) >= 10 ? substr($digits, -10) : $digits;
}

function ensureSalonSchema(PDO $pdo): void {
    static $checked = false;
    if ($checked) {
        return;
    }
    $checked = true;
    try {
        $hasSalonTable = $pdo->query("SHOW TABLES LIKE 'salon_workers'")->fetchColumn();
        if (!$hasSalonTable) {
            $pdo->exec("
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
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            ");
            $pdo->exec("
                CREATE TABLE IF NOT EXISTS salon_services (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    salon_worker_id INT NOT NULL,
                    name VARCHAR(120) NOT NULL,
                    price_inr INT NOT NULL DEFAULT 60,
                    duration_minutes INT NOT NULL DEFAULT 20,
                    is_active TINYINT(1) NOT NULL DEFAULT 1,
                    CONSTRAINT fk_salon_services_worker FOREIGN KEY (salon_worker_id) REFERENCES salon_workers(id) ON DELETE CASCADE
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            ");
            $pdo->exec("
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
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            ");
            $pdo->exec("
                INSERT IGNORE INTO salon_workers (id, worker_code, passcode, shop_name, barber_name, village_area, phone, availability, open_start_minute, close_end_minute, slot_duration_minutes, blocked_slot_keys)
                VALUES (1, 'SALON01', '1234', 'ApnoFix Royal Hair Salon', 'Pawan Sen (Master Barber)', 'Nokhra Main Market', '9829554433', 'AVAILABLE', 480, 1200, 20, '')
            ");
            $svcCount = (int) $pdo->query('SELECT COUNT(*) FROM salon_services WHERE salon_worker_id = 1')->fetchColumn();
            if ($svcCount === 0) {
                $pdo->exec("
                    INSERT INTO salon_services (salon_worker_id, name, price_inr, duration_minutes, is_active) VALUES
                    (1, 'Hair Cutting', 60, 20, 1),
                    (1, 'Shaving / Beard Trim', 40, 15, 1),
                    (1, 'Cutting + Shaving Combo', 90, 35, 1),
                    (1, 'Facial / Glow Cleanup', 200, 45, 1),
                    (1, 'Head Oil Massage', 50, 15, 1),
                    (1, 'Hair Color / Dye', 150, 40, 1)
                ");
            }
            try {
                $pdo->exec("ALTER TABLE alerts MODIFY COLUMN target_role ENUM('ADMIN', 'CUSTOMER', 'TECHNICIAN', 'SALON_WORKER', 'SALON_REMINDER') NOT NULL");
                $pdo->exec("ALTER TABLE fcm_tokens MODIFY COLUMN role ENUM('ADMIN', 'CUSTOMER', 'TECHNICIAN', 'SALON_WORKER', 'SALON_REMINDER') NOT NULL");
            } catch (Throwable $ignored) {
            }
        } else {
            try {
                $hasDurCol = $pdo->query("SHOW COLUMNS FROM salon_bookings LIKE 'duration_minutes'")->fetchColumn();
                if (!$hasDurCol) {
                    $pdo->exec("ALTER TABLE salon_bookings ADD COLUMN duration_minutes INT NOT NULL DEFAULT 20 AFTER slot_epoch_millis");
                }
            } catch (Throwable $ignored) {
            }
        }
        $pdo->exec("
            INSERT IGNORE INTO offers (id, title, subtitle, promo_code, discount_percent, max_discount_inr, is_active)
            VALUES (2, 'Salon Welcome Offer', 'Get 20% OFF (up to Rs.50) on your first Hair Salon 20-min slot!', 'SALONFIRST20', 20, 50, 1)
        ");
    } catch (Throwable $ignored) {
    }
}

function ensureAnalyticsSchema(PDO $pdo): void {
    static $checked = false;
    if ($checked) {
        return;
    }
    $checked = true;
    try {
        $pdo->exec("
            CREATE TABLE IF NOT EXISTS app_visitors (
                visitor_key VARCHAR(64) PRIMARY KEY,
                phone VARCHAR(20) NOT NULL DEFAULT '',
                visit_count INT NOT NULL DEFAULT 1,
                first_seen_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                last_seen_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
        ");
    } catch (Throwable $ignored) {
    }
}

function recordVisitorActivity(PDO $pdo, string $visitorId, string $phone, bool $isVisit): void {
    try {
        $cleanId = preg_replace('/[^a-zA-Z0-9_-]/', '', trim($visitorId)) ?? '';
        $phone10 = normalizePhone10($phone);
        $key = $cleanId !== '' ? substr($cleanId, 0, 64) : ($phone10 !== '' ? 'ph_' . $phone10 : '');
        if ($key === '') {
            return;
        }
        if ($isVisit) {
            $stmt = $pdo->prepare(
                'INSERT INTO app_visitors (visitor_key, phone, visit_count, first_seen_at, last_seen_at)
                 VALUES (?, ?, 1, NOW(), NOW())
                 ON DUPLICATE KEY UPDATE
                     phone = IF(? != "", ?, phone),
                     visit_count = visit_count + 1,
                     last_seen_at = NOW()'
            );
            $stmt->execute([$key, $phone10, $phone10, $phone10]);
        } else {
            $stmt = $pdo->prepare(
                'INSERT INTO app_visitors (visitor_key, phone, visit_count, first_seen_at, last_seen_at)
                 VALUES (?, ?, 1, NOW(), NOW())
                 ON DUPLICATE KEY UPDATE
                     phone = IF(? != "", ?, phone),
                     last_seen_at = NOW()'
            );
            $stmt->execute([$key, $phone10, $phone10, $phone10]);
        }
    } catch (Throwable $ignored) {
    }
}

function getAdminVisitorStats(PDO $pdo): array {
    try {
        $activeUsers = (int) $pdo->query(
            'SELECT COUNT(*) FROM app_visitors WHERE last_seen_at >= DATE_SUB(NOW(), INTERVAL 5 MINUTE)'
        )->fetchColumn();
        $totalVisitors = (int) $pdo->query('SELECT COUNT(*) FROM app_visitors')->fetchColumn();
        $totalVisits = (int) $pdo->query('SELECT COALESCE(SUM(visit_count), 0) FROM app_visitors')->fetchColumn();
        $todayVisitors = (int) $pdo->query(
            'SELECT COUNT(*) FROM app_visitors WHERE DATE(last_seen_at) = CURDATE()'
        )->fetchColumn();
        $registeredCustomers = (int) $pdo->query(
            'SELECT COUNT(DISTINCT RIGHT(REPLACE(REPLACE(TRIM(phone), " ", ""), "-", ""), 10)) FROM customers WHERE TRIM(phone) != ""'
        )->fetchColumn();
        return [
            'active_users' => $activeUsers,
            'total_visitors' => max($totalVisitors, $registeredCustomers),
            'total_visits' => max($totalVisits, $totalVisitors),
            'today_visitors' => $todayVisitors,
            'registered_customers' => $registeredCustomers,
        ];
    } catch (Throwable $ignored) {
        return [
            'active_users' => 0,
            'total_visitors' => 0,
            'total_visits' => 0,
            'today_visitors' => 0,
            'registered_customers' => 0,
        ];
    }
}

$action = $_GET['action'] ?? '';

try {
    $pdo = getDb();
    ensureSalonSchema($pdo);
    ensureAnalyticsSchema($pdo);

    switch ($action) {
        case 'health':
            sendJson(['ok' => true, 'service' => 'ApnoFix Hostinger API', 'timestamp' => time()]);
            break;

        case 'bootstrap':
            $phone = trim($_GET['phone'] ?? '');
            $phone10 = normalizePhone10($phone);
            $visitorId = trim((string) ($_GET['visitor_id'] ?? ''));
            $isVisit = !empty($_GET['is_visit']) && ((string) $_GET['is_visit']) === '1';
            recordVisitorActivity($pdo, $visitorId, $phone, $isVisit);
            $workers = $pdo->query('SELECT * FROM workers ORDER BY FIELD(availability, "AVAILABLE", "BUSY", "OFFLINE"), rating DESC, id ASC')->fetchAll();
            $reviews = $pdo->query('SELECT * FROM reviews ORDER BY created_at DESC LIMIT 100')->fetchAll();
            $offer = $pdo->query('SELECT * FROM offers WHERE id = 1 LIMIT 1')->fetch();
            $salonOffer = $pdo->query('SELECT * FROM offers WHERE id = 2 LIMIT 1')->fetch();

            $bookings = [];
            if ($phone10 !== '') {
                $stmt = $pdo->prepare(
                    'SELECT b.* FROM bookings b
                     LEFT JOIN workers w ON w.id = b.worker_id
                     WHERE RIGHT(REPLACE(REPLACE(TRIM(b.customer_phone), " ", ""), "-", ""), 10) = ?
                        OR RIGHT(REPLACE(REPLACE(TRIM(COALESCE(w.phone, "")), " ", ""), "-", ""), 10) = ?
                        OR EXISTS (
                            SELECT 1 FROM workers w2
                            WHERE LOWER(TRIM(w2.name)) = LOWER(TRIM(b.worker_name))
                              AND RIGHT(REPLACE(REPLACE(TRIM(COALESCE(w2.phone, "")), " ", ""), "-", ""), 10) = ?
                        )
                     ORDER BY b.created_at DESC LIMIT 100'
                );
                $stmt->execute([$phone10, $phone10, $phone10]);
                $bookings = $stmt->fetchAll();
            }

            $customerProfile = null;
            if ($phone10 !== '') {
                $custStmt = $pdo->prepare(
                    'SELECT phone, name, address, sim_verified
                     FROM customers
                     WHERE RIGHT(REPLACE(REPLACE(TRIM(phone), " ", ""), "-", ""), 10) = ?
                     ORDER BY updated_at DESC, id DESC
                     LIMIT 1'
                );
                $custStmt->execute([$phone10]);
                $custRow = $custStmt->fetch();
                if ($custRow) {
                    $customerProfile = $custRow;
                }
            }

            $salonWorkers = $pdo->query('SELECT * FROM salon_workers ORDER BY id ASC')->fetchAll();
            $salonServices = $pdo->query('SELECT * FROM salon_services ORDER BY id ASC')->fetchAll();
            $salonBookings = $pdo->query('SELECT * FROM salon_bookings ORDER BY created_at DESC LIMIT 200')->fetchAll();

            $adminClaimedStmt = $pdo->prepare('SELECT setting_key FROM admin_settings WHERE setting_key = ? LIMIT 1');
            $adminClaimedStmt->execute(['admin_pin_hash']);
            $adminClaimed = (bool) $adminClaimedStmt->fetch();

            sendJson([
                'ok' => true,
                'customer' => $customerProfile,
                'workers' => $workers,
                'reviews' => $reviews,
                'offer' => $offer ?: null,
                'salon_offer' => $salonOffer ?: null,
                'bookings' => $bookings,
                'salon_workers' => $salonWorkers,
                'salon_services' => $salonServices,
                'salon_bookings' => $salonBookings,
                'adminClaimed' => $adminClaimed,
            ]);
            break;

        case 'login_customer':
            $body = getJsonBody();
            $phone = preg_replace('/[^0-9+]/', '', (string) ($body['phone'] ?? ''));
            $name = trim((string) ($body['name'] ?? ''));
            $address = trim((string) ($body['address'] ?? ''));
            $simVerified = !empty($body['sim_verified']) ? 1 : 0;

            if (strlen($phone) < 10 || $name === '' || $address === '') {
                sendJson(['ok' => false, 'error' => 'Valid phone, name, and address are required'], 400);
            }

            $phone10 = normalizePhone10($phone);
            $existingStmt = $pdo->prepare(
                'SELECT id FROM customers
                 WHERE RIGHT(REPLACE(REPLACE(TRIM(phone), " ", ""), "-", ""), 10) = ?
                 ORDER BY updated_at DESC, id DESC
                 LIMIT 1'
            );
            $existingStmt->execute([$phone10]);
            $existingId = $existingStmt->fetchColumn();
            if ($existingId) {
                $updStmt = $pdo->prepare(
                    'UPDATE customers SET phone = ?, name = ?, address = ?, sim_verified = ? WHERE id = ?'
                );
                $updStmt->execute([$phone, $name, $address, $simVerified, (int) $existingId]);
            } else {
                $stmt = $pdo->prepare(
                    'INSERT INTO customers (phone, name, address, sim_verified) VALUES (?, ?, ?, ?)
                     ON DUPLICATE KEY UPDATE name = VALUES(name), address = VALUES(address), sim_verified = VALUES(sim_verified)'
                );
                $stmt->execute([$phone, $name, $address, $simVerified]);
            }
            $visitorId = trim((string) ($body['visitor_id'] ?? ''));
            recordVisitorActivity($pdo, $visitorId, $phone, false);
            sendJson(['ok' => true, 'phone' => $phone, 'name' => $name, 'address' => $address]);
            break;

        case 'create_booking':
            $body = getJsonBody();
            $customerName = trim((string) ($body['customer_name'] ?? ''));
            $customerPhone = preg_replace('/[^0-9+]/', '', (string) ($body['customer_phone'] ?? ''));
            $customerAddress = trim((string) ($body['customer_address'] ?? ''));
            $workerId = (int) ($body['worker_id'] ?? 0);
            $problemNote = trim((string) ($body['problem_note'] ?? ''));
            $preferredSlot = trim((string) ($body['preferred_slot'] ?? 'Today - Immediate'));

            if ($customerName === '' || strlen($customerPhone) < 10 || $customerAddress === '' || $workerId <= 0) {
                sendJson(['ok' => false, 'error' => 'Missing required booking fields'], 400);
            }

            $workerStmt = $pdo->prepare('SELECT * FROM workers WHERE id = ? LIMIT 1');
            $workerStmt->execute([$workerId]);
            $worker = $workerStmt->fetch();
            if (!$worker) {
                sendJson(['ok' => false, 'error' => 'Selected worker not found'], 404);
            }

            // Check if customer qualifies for New Customer Offer (0 previous non-cancelled bookings)
            $custPhone10 = normalizePhone10($customerPhone);
            $countStmt = $pdo->prepare('SELECT COUNT(*) FROM bookings WHERE RIGHT(REPLACE(REPLACE(customer_phone, " ", ""), "-", ""), 10) = ? AND status != "CANCELLED"');
            $countStmt->execute([$custPhone10]);
            $priorCount = (int) $countStmt->fetchColumn();

            $appliedOfferCode = null;
            $discountInr = 0;
            $baseCharge = (int) $worker['visit_charge_inr'];

            if ($priorCount === 0) {
                $offer = $pdo->query('SELECT * FROM offers WHERE id = 1 AND is_active = 1 LIMIT 1')->fetch();
                if ($offer) {
                    $appliedOfferCode = $offer['promo_code'];
                    $calc = (int) round($baseCharge * ((int) $offer['discount_percent']) / 100);
                    $discountInr = min($calc, (int) $offer['max_discount_inr']);
                }
            }

            $stmt = $pdo->prepare(
                'INSERT INTO bookings (customer_name, customer_phone, customer_address, worker_id, worker_name, category, problem_note, preferred_slot, applied_offer_code, discount_inr, estimated_visit_inr, status)
                 VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, "PENDING")'
            );
            $stmt->execute([
                $customerName,
                $customerPhone,
                $customerAddress,
                $workerId,
                $worker['name'],
                $worker['category'],
                $problemNote !== '' ? $problemNote : $worker['specialty'],
                $preferredSlot,
                $appliedOfferCode,
                $discountInr,
                max(0, $baseCharge - $discountInr),
            ]);
            $bookingId = (int) $pdo->lastInsertId();

            // Queue Admin Booking Alert
            $adminTitle = 'New Booking Alert - ApnoFix';
            $adminMsg = "$customerName ($customerPhone) booked {$worker['name']} ({$worker['category']}) at $customerAddress";
            $alertStmt = $pdo->prepare(
                'INSERT INTO alerts (target_role, target_phone, title, message, booking_id) VALUES ("ADMIN", NULL, ?, ?, ?)'
            );
            $alertStmt->execute([$adminTitle, $adminMsg, $bookingId]);

            // Send Free Firebase Push Notification to Admin devices (if configured)
            $adminTokens = $pdo->query('SELECT fcm_token FROM fcm_tokens WHERE role = "ADMIN"')->fetchAll(PDO::FETCH_COLUMN);
            sendFcmPushToTokens($adminTokens, 'ADMIN_BOOKING', $adminTitle, $adminMsg);

            sendJson([
                'ok' => true,
                'booking_id' => $bookingId,
                'discount_inr' => $discountInr,
                'applied_offer_code' => $appliedOfferCode,
            ]);
            break;

        case 'admin_claim_or_login':
            $body = getJsonBody();
            $pin = trim((string) ($body['pin'] ?? ''));
            $ownerPhone10 = normalizePhone10((string) ($body['owner_phone'] ?? ''));
            if ($ownerPhone10 !== OWNER_REQUIRED_SIM_LAST10) {
                sendJson(['ok' => false, 'error' => 'Mobile number not registered'], 403);
            }
            if (strlen($pin) < 4) {
                sendJson(['ok' => false, 'error' => 'PIN must be at least 4 characters'], 400);
            }

            $stmt = $pdo->prepare('SELECT setting_value FROM admin_settings WHERE setting_key = ? LIMIT 1');
            $stmt->execute(['admin_pin_hash']);
            $existing = $stmt->fetch();

            if (!$existing) {
                $hash = password_hash($pin, PASSWORD_BCRYPT);
                $ins = $pdo->prepare('INSERT INTO admin_settings (setting_key, setting_value) VALUES (?, ?)');
                $ins->execute(['admin_pin_hash', $hash]);
            } else {
                if (!password_verify($pin, $existing['setting_value'])) {
                    sendJson(['ok' => false, 'error' => 'Incorrect admin passcode'], 403);
                }
            }

            $rawToken = bin2hex(random_bytes(32));
            $tokenHash = hash('sha256', $rawToken);
            $sessStmt = $pdo->prepare('INSERT INTO admin_sessions (token_hash, expires_at) VALUES (?, DATE_ADD(NOW(), INTERVAL 7 DAY))');
            $sessStmt->execute([$tokenHash]);

            sendJson(['ok' => true, 'token' => $rawToken]);
            break;

        case 'admin_bookings':
            requireAdminAuth($pdo);
            $visitorId = trim((string) ($_GET['visitor_id'] ?? ''));
            if ($visitorId !== '') {
                recordVisitorActivity($pdo, $visitorId, OWNER_REQUIRED_SIM_LAST10, false);
            }
            $rows = $pdo->query('SELECT * FROM bookings ORDER BY created_at DESC LIMIT 100')->fetchAll();
            $stats = getAdminVisitorStats($pdo);
            sendJson(['ok' => true, 'bookings' => $rows, 'stats' => $stats]);
            break;

        case 'admin_visitor_stats':
            requireAdminAuth($pdo);
            $visitorId = trim((string) ($_GET['visitor_id'] ?? ''));
            if ($visitorId !== '') {
                recordVisitorActivity($pdo, $visitorId, OWNER_REQUIRED_SIM_LAST10, false);
            }
            sendJson(['ok' => true, 'stats' => getAdminVisitorStats($pdo)]);
            break;

        case 'admin_dispatch_booking':
            requireAdminAuth($pdo);
            $body = getJsonBody();
            $bookingId = (int) ($body['booking_id'] ?? 0);
            $stmt = $pdo->prepare('SELECT * FROM bookings WHERE id = ? LIMIT 1');
            $stmt->execute([$bookingId]);
            $booking = $stmt->fetch();
            if (!$booking) {
                sendJson(['ok' => false, 'error' => 'Booking not found'], 404);
            }

            $upd = $pdo->prepare('UPDATE bookings SET status = "DISPATCHED" WHERE id = ?');
            $upd->execute([$bookingId]);

            $custPhone10 = normalizePhone10((string) $booking['customer_phone']);

            // 1. Queue Technician Visit Alert for Customer Phone
            $custTitle = 'Technician Visit Alert - ApnoFix';
            $custMsg = "Technician {$booking['worker_name']} is on the way to {$booking['customer_address']}!";
            $alertStmt = $pdo->prepare(
                'INSERT INTO alerts (target_role, target_phone, title, message, booking_id) VALUES ("CUSTOMER", ?, ?, ?, ?)'
            );
            $alertStmt->execute([$custPhone10, $custTitle, $custMsg, $bookingId]);

            // Send Free Firebase Push Notification to Customer phone (if configured)
            $tokStmt = $pdo->prepare('SELECT DISTINCT fcm_token FROM fcm_tokens WHERE RIGHT(REPLACE(REPLACE(phone, " ", ""), "-", ""), 10) = ?');
            $tokStmt->execute([$custPhone10]);
            $custTokens = $tokStmt->fetchAll(PDO::FETCH_COLUMN);
            sendFcmPushToTokens($custTokens, 'CUSTOMER_VISIT', $custTitle, $custMsg);

            // 2. Queue & Push Job Dispatch Alert to Technician Phone
            $workerStmt = $pdo->prepare('SELECT name, phone FROM workers WHERE id = ? LIMIT 1');
            $workerStmt->execute([(int) $booking['worker_id']]);
            $workerRow = $workerStmt->fetch();
            if (!$workerRow && !empty($booking['worker_name'])) {
                $workerStmt = $pdo->prepare('SELECT name, phone FROM workers WHERE LOWER(TRIM(name)) = LOWER(TRIM(?)) LIMIT 1');
                $workerStmt->execute([trim((string) $booking['worker_name'])]);
                $workerRow = $workerStmt->fetch();
            }
            $workerPhone10 = $workerRow ? normalizePhone10((string) ($workerRow['phone'] ?? '')) : '';

            if ($workerPhone10 !== '') {
                $techTitle = 'New Job Dispatched - ApnoFix';
                $techMsg = "Job #$bookingId: Visit {$booking['customer_name']} ({$booking['customer_phone']}) at {$booking['customer_address']} - {$booking['problem_note']}";
                $techAlertStmt = $pdo->prepare(
                    'INSERT INTO alerts (target_role, target_phone, title, message, booking_id) VALUES ("TECHNICIAN", ?, ?, ?, ?)'
                );
                $techAlertStmt->execute([$workerPhone10, $techTitle, $techMsg, $bookingId]);

                $techTokStmt = $pdo->prepare('SELECT DISTINCT fcm_token FROM fcm_tokens WHERE RIGHT(REPLACE(REPLACE(TRIM(phone), " ", ""), "-", ""), 10) = ?');
                $techTokStmt->execute([$workerPhone10]);
                $techTokens = $techTokStmt->fetchAll(PDO::FETCH_COLUMN);
                sendFcmPushToTokens($techTokens, 'TECHNICIAN_JOB', $techTitle, $techMsg);
            }

            sendJson(['ok' => true]);
            break;

        case 'admin_update_booking_status':
            requireAdminAuth($pdo);
            $body = getJsonBody();
            $bookingId = (int) ($body['booking_id'] ?? 0);
            $status = (string) ($body['status'] ?? '');
            if ($bookingId <= 0 || !in_array($status, ['PENDING', 'DISPATCHED', 'COMPLETED', 'CANCELLED'], true)) {
                sendJson(['ok' => false, 'error' => 'Invalid booking or status'], 400);
            }
            $chk = $pdo->prepare('SELECT id FROM bookings WHERE id = ? LIMIT 1');
            $chk->execute([$bookingId]);
            if (!$chk->fetch()) {
                sendJson(['ok' => false, 'error' => 'Booking not found'], 404);
            }
            $upd = $pdo->prepare('UPDATE bookings SET status = ? WHERE id = ?');
            $upd->execute([$status, $bookingId]);
            sendJson(['ok' => true]);
            break;

        case 'technician_booking_status':
            $body = getJsonBody();
            $bookingId = (int) ($body['booking_id'] ?? 0);
            $workerPhone10 = normalizePhone10((string) ($body['worker_phone'] ?? ''));
            $status = (string) ($body['status'] ?? '');
            if ($bookingId <= 0 || $workerPhone10 === '' || $status !== 'COMPLETED') {
                sendJson(['ok' => false, 'error' => 'Invalid technician update request'], 400);
            }
            $bStmt = $pdo->prepare(
                'SELECT b.id FROM bookings b
                 LEFT JOIN workers w ON w.id = b.worker_id
                 WHERE b.id = ?
                   AND (
                       RIGHT(REPLACE(REPLACE(TRIM(COALESCE(w.phone, "")), " ", ""), "-", ""), 10) = ?
                       OR EXISTS (
                           SELECT 1 FROM workers w2
                           WHERE LOWER(TRIM(w2.name)) = LOWER(TRIM(b.worker_name))
                             AND RIGHT(REPLACE(REPLACE(TRIM(COALESCE(w2.phone, "")), " ", ""), "-", ""), 10) = ?
                       )
                   )
                 LIMIT 1'
            );
            $bStmt->execute([$bookingId, $workerPhone10, $workerPhone10]);
            if (!$bStmt->fetch()) {
                sendJson(['ok' => false, 'error' => 'Booking not assigned to this technician'], 403);
            }
            $upd = $pdo->prepare('UPDATE bookings SET status = "COMPLETED" WHERE id = ?');
            $upd->execute([$bookingId]);
            sendJson(['ok' => true]);
            break;

        case 'technician_toggle_availability':
            $body = getJsonBody();
            $workerId = (int) ($body['id'] ?? 0);
            $workerPhone10 = normalizePhone10((string) ($body['worker_phone'] ?? ''));
            $availability = (string) ($body['availability'] ?? 'AVAILABLE');
            if ($workerId <= 0 || $workerPhone10 === '' || !in_array($availability, ['AVAILABLE', 'BUSY', 'OFFLINE'], true)) {
                sendJson(['ok' => false, 'error' => 'Invalid availability request'], 400);
            }
            $wStmt = $pdo->prepare(
                'SELECT id FROM workers WHERE id = ? AND RIGHT(REPLACE(REPLACE(COALESCE(phone, ""), " ", ""), "-", ""), 10) = ? LIMIT 1'
            );
            $wStmt->execute([$workerId, $workerPhone10]);
            if (!$wStmt->fetch()) {
                sendJson(['ok' => false, 'error' => 'Mobile number not registered for worker'], 403);
            }
            $upd = $pdo->prepare('UPDATE workers SET availability = ? WHERE id = ?');
            $upd->execute([$availability, $workerId]);
            sendJson(['ok' => true]);
            break;

        case 'admin_save_worker':
            requireAdminAuth($pdo);
            $body = getJsonBody();
            $id = (int) ($body['id'] ?? 0);
            $name = trim((string) ($body['name'] ?? ''));
            $category = (string) ($body['category'] ?? 'ELECTRICIAN');
            $specialty = trim((string) ($body['specialty'] ?? ''));
            $villageArea = trim((string) ($body['village_area'] ?? ''));
            $phone = preg_replace('/[^0-9+]/', '', (string) ($body['phone'] ?? ''));
            $experienceYears = (int) ($body['experience_years'] ?? 2);
            $visitChargeInr = (int) ($body['visit_charge_inr'] ?? 150);
            $availability = (string) ($body['availability'] ?? 'AVAILABLE');
            $bio = trim((string) ($body['bio'] ?? ''));

            if ($name === '' || !in_array($category, ['ELECTRICIAN', 'PLUMBER', 'CCTV', 'ARCHITECT'], true)) {
                sendJson(['ok' => false, 'error' => 'Invalid worker details'], 400);
            }

            if ($id > 0) {
                $existsStmt = $pdo->prepare('SELECT id FROM workers WHERE id = ? LIMIT 1');
                $existsStmt->execute([$id]);
                if ($existsStmt->fetch()) {
                    $stmt = $pdo->prepare(
                        'UPDATE workers SET name=?, category=?, specialty=?, village_area=?, phone=?, experience_years=?, visit_charge_inr=?, availability=?, bio=? WHERE id=?'
                    );
                    $stmt->execute([$name, $category, $specialty, $villageArea, $phone, $experienceYears, $visitChargeInr, $availability, $bio, $id]);
                } else {
                    $stmt = $pdo->prepare(
                        'INSERT INTO workers (name, category, specialty, village_area, phone, experience_years, visit_charge_inr, availability, bio) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)'
                    );
                    $stmt->execute([$name, $category, $specialty, $villageArea, $phone, $experienceYears, $visitChargeInr, $availability, $bio]);
                    $id = (int) $pdo->lastInsertId();
                }
            } else {
                $stmt = $pdo->prepare(
                    'INSERT INTO workers (name, category, specialty, village_area, phone, experience_years, visit_charge_inr, availability, bio) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)'
                );
                $stmt->execute([$name, $category, $specialty, $villageArea, $phone, $experienceYears, $visitChargeInr, $availability, $bio]);
                $id = (int) $pdo->lastInsertId();
            }
            sendJson(['ok' => true, 'id' => $id]);
            break;

        case 'admin_toggle_availability':
            requireAdminAuth($pdo);
            $body = getJsonBody();
            $id = (int) ($body['id'] ?? 0);
            $availability = (string) ($body['availability'] ?? 'AVAILABLE');
            if (!in_array($availability, ['AVAILABLE', 'BUSY', 'OFFLINE'], true)) {
                sendJson(['ok' => false, 'error' => 'Invalid availability'], 400);
            }
            $stmt = $pdo->prepare('UPDATE workers SET availability = ? WHERE id = ?');
            $stmt->execute([$availability, $id]);
            sendJson(['ok' => true]);
            break;

        case 'admin_delete_worker':
            requireAdminAuth($pdo);
            $body = getJsonBody();
            $id = (int) ($body['id'] ?? 0);
            $stmt = $pdo->prepare('DELETE FROM workers WHERE id = ?');
            $stmt->execute([$id]);
            sendJson(['ok' => true]);
            break;

        case 'submit_review':
            $body = getJsonBody();
            $workerId = (int) ($body['worker_id'] ?? 0);
            $customerName = trim((string) ($body['customer_name'] ?? ''));
            $customerPhone = preg_replace('/[^0-9+]/', '', (string) ($body['customer_phone'] ?? ''));
            $rating = max(1, min(5, (int) ($body['rating'] ?? 5)));
            $comment = trim((string) ($body['comment'] ?? ''));

            if ($workerId <= 0 || $customerName === '' || $comment === '') {
                sendJson(['ok' => false, 'error' => 'Incomplete review data'], 400);
            }

            $stmt = $pdo->prepare('INSERT INTO reviews (worker_id, customer_name, customer_phone, rating, comment) VALUES (?, ?, ?, ?, ?)');
            $stmt->execute([$workerId, $customerName, $customerPhone, $rating, $comment]);

            $agg = $pdo->prepare('SELECT AVG(rating) AS avg_r, COUNT(*) AS cnt FROM reviews WHERE worker_id = ? AND is_visible = 1');
            $agg->execute([$workerId]);
            $stats = $agg->fetch();
            $upd = $pdo->prepare('UPDATE workers SET rating = ?, review_count = ? WHERE id = ?');
            $upd->execute([round((float) ($stats['avg_r'] ?? 5.0), 2), (int) ($stats['cnt'] ?? 0), $workerId]);

            sendJson(['ok' => true]);
            break;

        case 'admin_moderate_review':
            requireAdminAuth($pdo);
            $body = getJsonBody();
            $reviewId = (int) ($body['review_id'] ?? 0);
            $delete = !empty($body['delete']);
            if ($delete) {
                $stmt = $pdo->prepare('DELETE FROM reviews WHERE id = ?');
                $stmt->execute([$reviewId]);
            } else {
                $isVisible = !empty($body['is_visible']) ? 1 : 0;
                $reply = isset($body['admin_reply']) ? trim((string) $body['admin_reply']) : null;
                $stmt = $pdo->prepare('UPDATE reviews SET is_visible = ?, admin_reply = ? WHERE id = ?');
                $stmt->execute([$isVisible, $reply, $reviewId]);
            }
            sendJson(['ok' => true]);
            break;

        case 'admin_save_offer':
            requireAdminAuth($pdo);
            $body = getJsonBody();
            $offerId = in_array((int) ($body['id'] ?? 1), [1, 2], true) ? (int) $body['id'] : 1;
            $title = trim((string) ($body['title'] ?? ''));
            $subtitle = trim((string) ($body['subtitle'] ?? ''));
            $defaultPromo = $offerId === 2 ? 'SALONFIRST20' : 'APNOFIRST20';
            $promoCode = strtoupper(trim((string) ($body['promo_code'] ?? $defaultPromo)));
            $discountPercent = max(0, min(90, (int) ($body['discount_percent'] ?? 20)));
            $maxDiscountInr = max(0, (int) ($body['max_discount_inr'] ?? ($offerId === 2 ? 50 : 100)));
            $isActive = !empty($body['is_active']) ? 1 : 0;

            $stmt = $pdo->prepare(
                'INSERT INTO offers (id, title, subtitle, promo_code, discount_percent, max_discount_inr, is_active)
                 VALUES (?, ?, ?, ?, ?, ?, ?)
                 ON DUPLICATE KEY UPDATE title=VALUES(title), subtitle=VALUES(subtitle), promo_code=VALUES(promo_code), discount_percent=VALUES(discount_percent), max_discount_inr=VALUES(max_discount_inr), is_active=VALUES(is_active)'
            );
            $stmt->execute([$offerId, $title, $subtitle, $promoCode, $discountPercent, $maxDiscountInr, $isActive]);
            sendJson(['ok' => true]);
            break;

        case 'create_salon_booking':
            $body = getJsonBody();
            $salonWorkerId = (int) ($body['salon_worker_id'] ?? 0);
            $salonWorkerName = trim((string) ($body['salon_worker_name'] ?? ''));
            $salonWorkerPhone = preg_replace('/[^0-9+]/', '', (string) ($body['salon_worker_phone'] ?? ''));
            $customerName = trim((string) ($body['customer_name'] ?? ''));
            $customerPhone = preg_replace('/[^0-9+]/', '', (string) ($body['customer_phone'] ?? ''));
            $customerAddress = trim((string) ($body['customer_address'] ?? ''));
            $serviceNames = trim((string) ($body['service_names'] ?? ''));
            $totalPriceInr = max(0, (int) ($body['total_price_inr'] ?? 60));
            $dateKey = trim((string) ($body['date_key'] ?? ''));
            $slotStartMinute = (int) ($body['slot_start_minute'] ?? 0);
            $slotLabel = trim((string) ($body['slot_label'] ?? ''));
            $slotEpochMillis = (int) ($body['slot_epoch_millis'] ?? 0);
            $durationMinutes = max(5, min(240, (int) ($body['duration_minutes'] ?? 20)));

            if ($salonWorkerId <= 0 || $customerName === '' || strlen($customerPhone) < 10 || $dateKey === '' || $slotLabel === '') {
                sendJson(['ok' => false, 'error' => 'Missing salon slot booking fields'], 400);
            }

            // Ensure slot interval [slotStartMinute, slotStartMinute + durationMinutes) does not overlap any existing booking
            $newStart = $slotStartMinute;
            $newEnd = $slotStartMinute + $durationMinutes;
            $checkStmt = $pdo->prepare(
                'SELECT slot_start_minute, COALESCE(duration_minutes, 20) AS duration_minutes, slot_label
                 FROM salon_bookings
                 WHERE salon_worker_id = ? AND date_key = ? AND status != "CANCELLED"'
            );
            $checkStmt->execute([$salonWorkerId, $dateKey]);
            foreach ($checkStmt->fetchAll() as $existingRow) {
                $exStart = (int) $existingRow['slot_start_minute'];
                $exDur = max(5, (int) ($existingRow['duration_minutes'] ?? 20));
                $exEnd = $exStart + $exDur;
                if ($exStart < $newEnd && $exEnd > $newStart) {
                    sendJson([
                        'ok' => false,
                        'error' => "Slot overlaps existing booking ({$existingRow['slot_label']})"
                    ], 409);
                }
            }

            $swStmt = $pdo->prepare('SELECT * FROM salon_workers WHERE id = ? LIMIT 1');
            $swStmt->execute([$salonWorkerId]);
            $swRow = $swStmt->fetch();
            if ($swRow) {
                if ($salonWorkerName === '') {
                    $salonWorkerName = $swRow['shop_name'] . ' (' . $swRow['barber_name'] . ')';
                }
                if ($salonWorkerPhone === '') {
                    $salonWorkerPhone = (string) $swRow['phone'];
                }
            }

            $insStmt = $pdo->prepare(
                'INSERT INTO salon_bookings (salon_worker_id, salon_worker_name, salon_worker_phone, customer_name, customer_phone, customer_address, service_names, total_price_inr, date_key, slot_start_minute, slot_label, slot_epoch_millis, duration_minutes, status)
                 VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, "PENDING")'
            );
            $insStmt->execute([
                $salonWorkerId,
                $salonWorkerName,
                $salonWorkerPhone,
                $customerName,
                $customerPhone,
                $customerAddress,
                $serviceNames,
                $totalPriceInr,
                $dateKey,
                $slotStartMinute,
                $slotLabel,
                $slotEpochMillis,
                $durationMinutes,
            ]);
            $salonBookingId = (int) $pdo->lastInsertId();

            // IMPORTANT: Send Salon booking short SMS alert ONLY to Salon Worker (NEVER ring/alert Owner!)
            $workerPhone10 = normalizePhone10($salonWorkerPhone);
            if ($workerPhone10 !== '') {
                $workerTitle = 'Salon Slot SMS';
                $workerMsg = "$slotLabel (${durationMinutes}m, $dateKey) • $customerName ($customerPhone) • $serviceNames • Rs.$totalPriceInr";
                $aStmt = $pdo->prepare(
                    'INSERT INTO alerts (target_role, target_phone, title, message, booking_id) VALUES ("SALON_WORKER", ?, ?, ?, ?)'
                );
                $aStmt->execute([$workerPhone10, $workerTitle, $workerMsg, $salonBookingId]);

                $tokStmt = $pdo->prepare('SELECT DISTINCT fcm_token FROM fcm_tokens WHERE RIGHT(REPLACE(REPLACE(phone, " ", ""), "-", ""), 10) = ?');
                $tokStmt->execute([$workerPhone10]);
                $workerTokens = $tokStmt->fetchAll(PDO::FETCH_COLUMN);
                sendFcmPushToTokens($workerTokens, 'SALON_WORKER', $workerTitle, $workerMsg);
                if (function_exists('sendOptionalSms')) {
                    sendOptionalSms($workerPhone10, "ApnoFix Salon: $workerMsg");
                }
            }

            sendJson(['ok' => true, 'booking_id' => $salonBookingId]);
            break;

        case 'salon_worker_update':
            $body = getJsonBody();
            $workerCode = strtoupper(trim((string) ($body['worker_code'] ?? '')));
            $passcode = trim((string) ($body['passcode'] ?? ''));
            $workerPhone10 = normalizePhone10((string) ($body['worker_phone'] ?? ''));

            if ($workerPhone10 === '') {
                sendJson(['ok' => false, 'error' => 'Mobile number not registered'], 403);
            }
            if ($workerCode !== '') {
                $wStmt = $pdo->prepare('SELECT * FROM salon_workers WHERE UPPER(worker_code) = ? AND passcode = ? LIMIT 1');
                $wStmt->execute([$workerCode, $passcode]);
            } else {
                $wStmt = $pdo->prepare('SELECT * FROM salon_workers WHERE RIGHT(REPLACE(REPLACE(phone, " ", ""), "-", ""), 10) = ? AND passcode = ? LIMIT 1');
                $wStmt->execute([$workerPhone10, $passcode]);
            }
            $sw = $wStmt->fetch();
            if (!$sw) {
                sendJson(['ok' => false, 'error' => 'Mobile number not registered or wrong PIN'], 403);
            }
            $registeredPhone10 = normalizePhone10((string) ($sw['phone'] ?? ''));
            if ($registeredPhone10 === '' || $workerPhone10 !== $registeredPhone10) {
                sendJson(['ok' => false, 'error' => 'Mobile number not registered'], 403);
            }
            $swId = (int) $sw['id'];

            if (isset($body['availability']) || isset($body['open_start_minute']) || isset($body['close_end_minute']) || isset($body['slot_duration_minutes']) || isset($body['blocked_slot_keys'])) {
                $availability = (string) ($body['availability'] ?? $sw['availability']);
                if (!in_array($availability, ['AVAILABLE', 'BUSY', 'OFFLINE'], true)) {
                    $availability = $sw['availability'];
                }
                $openStart = (int) ($body['open_start_minute'] ?? $sw['open_start_minute']);
                $closeEnd = (int) ($body['close_end_minute'] ?? $sw['close_end_minute']);
                $slotMins = max(10, min(60, (int) ($body['slot_duration_minutes'] ?? $sw['slot_duration_minutes'])));
                $blocked = (string) ($body['blocked_slot_keys'] ?? $sw['blocked_slot_keys']);

                $upd = $pdo->prepare(
                    'UPDATE salon_workers SET availability=?, open_start_minute=?, close_end_minute=?, slot_duration_minutes=?, blocked_slot_keys=? WHERE id=?'
                );
                $upd->execute([$availability, $openStart, $closeEnd, $slotMins, $blocked, $swId]);
            }

            if (isset($body['service_name'])) {
                $sId = (int) ($body['service_id'] ?? 0);
                $sName = trim((string) $body['service_name']);
                $sPrice = max(0, (int) ($body['service_price_inr'] ?? 50));
                $sDur = max(5, (int) ($body['service_duration_minutes'] ?? 20));
                $sActive = !isset($body['service_is_active']) || !empty($body['service_is_active']) ? 1 : 0;
                if ($sName !== '') {
                    if ($sId > 0) {
                        $sUpd = $pdo->prepare('UPDATE salon_services SET name=?, price_inr=?, duration_minutes=?, is_active=? WHERE id=? AND salon_worker_id=?');
                        $sUpd->execute([$sName, $sPrice, $sDur, $sActive, $sId, $swId]);
                    } else {
                        $sIns = $pdo->prepare('INSERT INTO salon_services (salon_worker_id, name, price_inr, duration_minutes, is_active) VALUES (?, ?, ?, ?, ?)');
                        $sIns->execute([$swId, $sName, $sPrice, $sDur, $sActive]);
                    }
                }
            }

            if (isset($body['delete_service_id'])) {
                $delId = (int) $body['delete_service_id'];
                $dStmt = $pdo->prepare('DELETE FROM salon_services WHERE id = ? AND salon_worker_id = ?');
                $dStmt->execute([$delId, $swId]);
            }

            if (isset($body['salon_offer_title'])) {
                $oTitle = trim((string) ($body['salon_offer_title'] ?? 'Salon Welcome Offer'));
                $oSubtitle = trim((string) ($body['salon_offer_subtitle'] ?? ''));
                $oPromo = strtoupper(trim((string) ($body['salon_offer_promo_code'] ?? 'SALONFIRST20')));
                $oPct = max(0, min(90, (int) ($body['salon_offer_discount_percent'] ?? 20)));
                $oMax = max(0, (int) ($body['salon_offer_max_discount_inr'] ?? 50));
                $oActive = !empty($body['salon_offer_is_active']) ? 1 : 0;
                $oStmt = $pdo->prepare(
                    'INSERT INTO offers (id, title, subtitle, promo_code, discount_percent, max_discount_inr, is_active)
                     VALUES (2, ?, ?, ?, ?, ?, ?)
                     ON DUPLICATE KEY UPDATE title=VALUES(title), subtitle=VALUES(subtitle), promo_code=VALUES(promo_code), discount_percent=VALUES(discount_percent), max_discount_inr=VALUES(max_discount_inr), is_active=VALUES(is_active)'
                );
                $oStmt->execute([$oTitle, $oSubtitle, $oPromo, $oPct, $oMax, $oActive]);
            }

            sendJson(['ok' => true]);
            break;

        case 'salon_worker_booking_status':
            $body = getJsonBody();
            $bookingId = (int) ($body['booking_id'] ?? 0);
            $status = (string) ($body['status'] ?? '');
            if (!in_array($status, ['PENDING', 'DISPATCHED', 'COMPLETED', 'CANCELLED'], true)) {
                sendJson(['ok' => false, 'error' => 'Invalid booking status'], 400);
            }
            $workerCode = strtoupper(trim((string) ($body['worker_code'] ?? '')));
            $passcode = trim((string) ($body['passcode'] ?? ''));
            $workerPhone10 = normalizePhone10((string) ($body['worker_phone'] ?? ''));
            if ($status !== 'CANCELLED') {
                if ($workerPhone10 === '') {
                    sendJson(['ok' => false, 'error' => 'Mobile number not registered'], 403);
                }
                if ($workerCode !== '') {
                    $wStmt = $pdo->prepare('SELECT id, phone FROM salon_workers WHERE UPPER(worker_code) = ? AND passcode = ? LIMIT 1');
                    $wStmt->execute([$workerCode, $passcode]);
                } else {
                    $wStmt = $pdo->prepare('SELECT id, phone FROM salon_workers WHERE RIGHT(REPLACE(REPLACE(phone, " ", ""), "-", ""), 10) = ? AND passcode = ? LIMIT 1');
                    $wStmt->execute([$workerPhone10, $passcode]);
                }
                $swRow = $wStmt->fetch();
                if (!$swRow) {
                    sendJson(['ok' => false, 'error' => 'Mobile number not registered'], 403);
                }
                $reg10 = normalizePhone10((string) ($swRow['phone'] ?? ''));
                if ($reg10 === '' || $workerPhone10 !== $reg10) {
                    sendJson(['ok' => false, 'error' => 'Mobile number not registered'], 403);
                }
            }
            $upd = $pdo->prepare('UPDATE salon_bookings SET status = ? WHERE id = ?');
            $upd->execute([$status, $bookingId]);
            sendJson(['ok' => true]);
            break;

        case 'admin_save_salon_worker':
            requireAdminAuth($pdo);
            $body = getJsonBody();
            $id = (int) ($body['id'] ?? 0);
            $workerCode = strtoupper(trim((string) ($body['worker_code'] ?? '')));
            $passcode = trim((string) ($body['passcode'] ?? '1234'));
            $shopName = trim((string) ($body['shop_name'] ?? 'ApnoFix Hair Salon'));
            $barberName = trim((string) ($body['barber_name'] ?? ''));
            $villageArea = trim((string) ($body['village_area'] ?? 'Nokhra'));
            $phone = preg_replace('/[^0-9+]/', '', (string) ($body['phone'] ?? ''));
            $availability = (string) ($body['availability'] ?? 'AVAILABLE');
            $openStart = (int) ($body['open_start_minute'] ?? 480);
            $closeEnd = (int) ($body['close_end_minute'] ?? 1200);
            $slotMins = max(10, min(60, (int) ($body['slot_duration_minutes'] ?? 20)));

            if ($workerCode === '' || $barberName === '') {
                sendJson(['ok' => false, 'error' => 'Worker ID and name are required'], 400);
            }
            if (!in_array($availability, ['AVAILABLE', 'BUSY', 'OFFLINE'], true)) {
                $availability = 'AVAILABLE';
            }

            if ($id > 0) {
                $stmt = $pdo->prepare(
                    'UPDATE salon_workers SET worker_code=?, passcode=?, shop_name=?, barber_name=?, village_area=?, phone=?, availability=?, open_start_minute=?, close_end_minute=?, slot_duration_minutes=? WHERE id=?'
                );
                $stmt->execute([$workerCode, $passcode, $shopName, $barberName, $villageArea, $phone, $availability, $openStart, $closeEnd, $slotMins, $id]);
            } else {
                $stmt = $pdo->prepare(
                    'INSERT INTO salon_workers (worker_code, passcode, shop_name, barber_name, village_area, phone, availability, open_start_minute, close_end_minute, slot_duration_minutes, blocked_slot_keys) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, "")'
                );
                $stmt->execute([$workerCode, $passcode, $shopName, $barberName, $villageArea, $phone, $availability, $openStart, $closeEnd, $slotMins]);
                $id = (int) $pdo->lastInsertId();
                $seedSvc = $pdo->prepare('INSERT INTO salon_services (salon_worker_id, name, price_inr, duration_minutes, is_active) VALUES (?, ?, ?, 20, 1)');
                $seedSvc->execute([$id, 'Hair Cutting', 60]);
                $seedSvc->execute([$id, 'Shaving / Beard Trim', 40]);
                $seedSvc->execute([$id, 'Facial / Cleanup', 180]);
            }
            sendJson(['ok' => true, 'id' => $id]);
            break;

        case 'admin_delete_salon_worker':
            requireAdminAuth($pdo);
            $body = getJsonBody();
            $id = (int) ($body['id'] ?? 0);
            $stmt = $pdo->prepare('DELETE FROM salon_workers WHERE id = ?');
            $stmt->execute([$id]);
            sendJson(['ok' => true]);
            break;

        case 'register_fcm_token':
            $body = getJsonBody();
            $role = strtoupper(trim((string) ($body['role'] ?? 'CUSTOMER')));
            if (!in_array($role, ['ADMIN', 'CUSTOMER', 'TECHNICIAN', 'SALON_WORKER', 'SALON_REMINDER'], true)) {
                $role = 'CUSTOMER';
            }
            $phone = normalizePhone10((string) ($body['phone'] ?? ''));
            $fcmToken = trim((string) ($body['fcm_token'] ?? ''));
            if ($fcmToken === '') {
                sendJson(['ok' => false, 'error' => 'Missing FCM token'], 400);
            }
            $stmt = $pdo->prepare(
                'INSERT INTO fcm_tokens (role, phone, fcm_token) VALUES (?, ?, ?)
                 ON DUPLICATE KEY UPDATE role = VALUES(role), phone = VALUES(phone)'
            );
            $stmt->execute([$role, $phone, $fcmToken]);
            sendJson(['ok' => true]);
            break;

        case 'poll_alerts':
            $role = strtoupper(trim((string) ($_GET['role'] ?? 'CUSTOMER')));
            $phone10 = normalizePhone10((string) ($_GET['phone'] ?? ''));
            $visitorId = trim((string) ($_GET['visitor_id'] ?? ''));
            recordVisitorActivity($pdo, $visitorId, $phone10, false);

            if ($role === 'ADMIN') {
                requireAdminAuth($pdo);
                $rows = $pdo->query('SELECT * FROM alerts WHERE target_role = "ADMIN" AND is_delivered = 0 ORDER BY created_at ASC LIMIT 10')->fetchAll();
            } else {
                if ($phone10 === '') {
                    sendJson(['ok' => true, 'alerts' => []]);
                }
                $stmt = $pdo->prepare(
                    'SELECT * FROM alerts
                     WHERE target_role IN ("CUSTOMER", "TECHNICIAN", "SALON_WORKER", "SALON_REMINDER")
                       AND RIGHT(REPLACE(REPLACE(COALESCE(target_phone, ""), " ", ""), "-", ""), 10) = ?
                       AND is_delivered = 0
                     ORDER BY created_at ASC LIMIT 10'
                );
                $stmt->execute([$phone10]);
                $rows = $stmt->fetchAll();
            }

            if (!empty($rows)) {
                $ids = array_map(fn($r) => (int) $r['id'], $rows);
                $placeholders = implode(',', array_fill(0, count($ids), '?'));
                $upd = $pdo->prepare("UPDATE alerts SET is_delivered = 1 WHERE id IN ($placeholders)");
                $upd->execute($ids);
            }

            sendJson(['ok' => true, 'alerts' => $rows]);
            break;

        default:
            sendJson(['ok' => false, 'error' => 'Unknown API action'], 404);
    }
} catch (Throwable $e) {
    sendJson(['ok' => false, 'error' => 'Server error occurred'], 500);
}
