<?php
/**
 * ApnoFix REST API for Hostinger PHP + MySQL
 * Powered by ANKHIYA LOGISTIC NOKHRA
 */

declare(strict_types=1);
require_once __DIR__ . '/config.php';

const OWNER_REQUIRED_SIM_LAST10 = '6367163229';

function normalizePhone10(string $raw): string {
    $digits = preg_replace('/[^0-9]/', '', $raw) ?? '';
    return strlen($digits) >= 10 ? substr($digits, -10) : $digits;
}

$action = $_GET['action'] ?? '';

try {
    $pdo = getDb();

    switch ($action) {
        case 'health':
            sendJson(['ok' => true, 'service' => 'ApnoFix Hostinger API', 'timestamp' => time()]);
            break;

        case 'bootstrap':
            $phone = trim($_GET['phone'] ?? '');
            $phone10 = normalizePhone10($phone);
            $workers = $pdo->query('SELECT * FROM workers ORDER BY FIELD(availability, "AVAILABLE", "BUSY", "OFFLINE"), rating DESC, id ASC')->fetchAll();
            $reviews = $pdo->query('SELECT * FROM reviews ORDER BY created_at DESC LIMIT 100')->fetchAll();
            $offer = $pdo->query('SELECT * FROM offers WHERE id = 1 LIMIT 1')->fetch();

            $bookings = [];
            if ($phone10 !== '') {
                $stmt = $pdo->prepare('SELECT * FROM bookings WHERE RIGHT(REPLACE(REPLACE(customer_phone, " ", ""), "-", ""), 10) = ? ORDER BY created_at DESC LIMIT 50');
                $stmt->execute([$phone10]);
                $bookings = $stmt->fetchAll();
            }

            $adminClaimedStmt = $pdo->prepare('SELECT setting_key FROM admin_settings WHERE setting_key = ? LIMIT 1');
            $adminClaimedStmt->execute(['admin_pin_hash']);
            $adminClaimed = (bool) $adminClaimedStmt->fetch();

            sendJson([
                'ok' => true,
                'workers' => $workers,
                'reviews' => $reviews,
                'offer' => $offer ?: null,
                'bookings' => $bookings,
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

            $stmt = $pdo->prepare(
                'INSERT INTO customers (phone, name, address, sim_verified) VALUES (?, ?, ?, ?)
                 ON DUPLICATE KEY UPDATE name = VALUES(name), address = VALUES(address), sim_verified = VALUES(sim_verified)'
            );
            $stmt->execute([$phone, $name, $address, $simVerified]);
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
                sendJson(['ok' => false, 'error' => 'Owner SIM 6367163229 is required on mobile to login'], 403);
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
            $rows = $pdo->query('SELECT * FROM bookings ORDER BY created_at DESC LIMIT 100')->fetchAll();
            sendJson(['ok' => true, 'bookings' => $rows]);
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
            $workerPhone10 = $workerRow ? normalizePhone10((string) ($workerRow['phone'] ?? '')) : '';

            if ($workerPhone10 !== '') {
                $techTitle = 'New Job Dispatched - ApnoFix';
                $techMsg = "Job #$bookingId: Visit {$booking['customer_name']} ({$booking['customer_phone']}) at {$booking['customer_address']} - {$booking['problem_note']}";
                $techAlertStmt = $pdo->prepare(
                    'INSERT INTO alerts (target_role, target_phone, title, message, booking_id) VALUES ("TECHNICIAN", ?, ?, ?, ?)'
                );
                $techAlertStmt->execute([$workerPhone10, $techTitle, $techMsg, $bookingId]);

                $techTokStmt = $pdo->prepare('SELECT DISTINCT fcm_token FROM fcm_tokens WHERE RIGHT(REPLACE(REPLACE(phone, " ", ""), "-", ""), 10) = ?');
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
            if (!in_array($status, ['PENDING', 'DISPATCHED', 'COMPLETED', 'CANCELLED'], true)) {
                sendJson(['ok' => false, 'error' => 'Invalid status'], 400);
            }
            $upd = $pdo->prepare('UPDATE bookings SET status = ? WHERE id = ?');
            $upd->execute([$status, $bookingId]);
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
            $title = trim((string) ($body['title'] ?? ''));
            $subtitle = trim((string) ($body['subtitle'] ?? ''));
            $promoCode = strtoupper(trim((string) ($body['promo_code'] ?? 'APNOFIRST20')));
            $discountPercent = max(0, min(90, (int) ($body['discount_percent'] ?? 20)));
            $maxDiscountInr = max(0, (int) ($body['max_discount_inr'] ?? 100));
            $isActive = !empty($body['is_active']) ? 1 : 0;

            $stmt = $pdo->prepare(
                'INSERT INTO offers (id, title, subtitle, promo_code, discount_percent, max_discount_inr, is_active)
                 VALUES (1, ?, ?, ?, ?, ?, ?)
                 ON DUPLICATE KEY UPDATE title=VALUES(title), subtitle=VALUES(subtitle), promo_code=VALUES(promo_code), discount_percent=VALUES(discount_percent), max_discount_inr=VALUES(max_discount_inr), is_active=VALUES(is_active)'
            );
            $stmt->execute([$title, $subtitle, $promoCode, $discountPercent, $maxDiscountInr, $isActive]);
            sendJson(['ok' => true]);
            break;

        case 'register_fcm_token':
            $body = getJsonBody();
            $role = strtoupper(trim((string) ($body['role'] ?? 'CUSTOMER')));
            if (!in_array($role, ['ADMIN', 'CUSTOMER', 'TECHNICIAN'], true)) {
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

            if ($role === 'ADMIN') {
                requireAdminAuth($pdo);
                $rows = $pdo->query('SELECT * FROM alerts WHERE target_role = "ADMIN" AND is_delivered = 0 ORDER BY created_at ASC LIMIT 10')->fetchAll();
            } else {
                if ($phone10 === '') {
                    sendJson(['ok' => true, 'alerts' => []]);
                }
                $stmt = $pdo->prepare(
                    'SELECT * FROM alerts
                     WHERE target_role IN ("CUSTOMER", "TECHNICIAN")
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
