<?php
/**
 * ApnoFix Hostinger Configuration + Free Firebase FCM HTTP v1 Helper
 * Replace placeholders with your Hostinger MySQL details and optional Firebase Service Account JSON path.
 */

declare(strict_types=1);

define('DB_HOST', getenv('APNOFIX_DB_HOST') ?: 'localhost');
define('DB_NAME', getenv('APNOFIX_DB_NAME') ?: 'YOUR_HOSTINGER_DB_NAME');
define('DB_USER', getenv('APNOFIX_DB_USER') ?: 'YOUR_HOSTINGER_DB_USER');
define('DB_PASS', getenv('APNOFIX_DB_PASS') ?: 'YOUR_HOSTINGER_DB_PASSWORD');

// Optional: Path to your Firebase Service Account JSON (keep OUTSIDE public_html if possible, e.g. dirname(__DIR__, 2) . '/firebase-service-account.json')
define('FIREBASE_SERVICE_ACCOUNT_PATH', getenv('APNOFIX_FIREBASE_SA_PATH') ?: dirname(__DIR__, 2) . '/firebase-service-account.json');

// Optional: Webhook URL (e.g. Fast2SMS / MSG91 proxy) to send automated SMS for Salon Worker & 5-min reminders
define('SMS_WEBHOOK_URL', getenv('APNOFIX_SMS_WEBHOOK_URL') ?: '');

header('Content-Type: application/json; charset=utf-8');
header('X-Content-Type-Options: nosniff');

function getDb(): PDO {
    static $pdo = null;
    if ($pdo === null) {
        $dsn = 'mysql:host=' . DB_HOST . ';dbname=' . DB_NAME . ';charset=utf8mb4';
        $pdo = new PDO($dsn, DB_USER, DB_PASS, [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES => false,
        ]);
    }
    return $pdo;
}

function sendJson(array $data, int $statusCode = 200): void {
    http_response_code($statusCode);
    echo json_encode($data, JSON_UNESCAPED_UNICODE);
    exit;
}

function getJsonBody(): array {
    $raw = file_get_contents('php://input');
    if (!$raw) {
        return [];
    }
    $decoded = json_decode($raw, true);
    return is_array($decoded) ? $decoded : [];
}

function requireAdminAuth(PDO $pdo): void {
    $authHeader = $_SERVER['HTTP_AUTHORIZATION'] ?? '';
    if (!preg_match('/^Bearer\s+([a-f0-9]{64})$/i', $authHeader, $matches)) {
        sendJson(['ok' => false, 'error' => 'Admin authorization required'], 401);
    }
    $tokenHash = hash('sha256', $matches[1]);
    $stmt = $pdo->prepare('SELECT token_hash FROM admin_sessions WHERE token_hash = ? AND expires_at > NOW() LIMIT 1');
    $stmt->execute([$tokenHash]);
    if (!$stmt->fetch()) {
        sendJson(['ok' => false, 'error' => 'Invalid or expired admin session'], 401);
    }
}

function base64UrlEncode(string $data): string {
    return rtrim(strtr(base64_encode($data), '+/', '-_'), '=');
}

function getFirebaseAccessToken(array $sa): ?string {
    $now = time();
    $header = base64UrlEncode(json_encode(['alg' => 'RS256', 'typ' => 'JWT']));
    $claims = base64UrlEncode(json_encode([
        'iss' => $sa['client_email'],
        'scope' => 'https://www.googleapis.com/auth/firebase.messaging',
        'aud' => 'https://oauth2.googleapis.com/token',
        'iat' => $now,
        'exp' => $now + 3600,
    ]));
    $signatureInput = "$header.$claims";
    $signature = '';
    if (!openssl_sign($signatureInput, $signature, $sa['private_key'], OPENSSL_ALGO_SHA256)) {
        return null;
    }
    $jwt = "$signatureInput." . base64UrlEncode($signature);

    $ch = curl_init('https://oauth2.googleapis.com/token');
    curl_setopt_array($ch, [
        CURLOPT_POST => true,
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_TIMEOUT => 8,
        CURLOPT_POSTFIELDS => http_build_query([
            'grant_type' => 'urn:ietf:params:oauth:grant-type:jwt-bearer',
            'assertion' => $jwt,
        ]),
    ]);
    $resp = curl_exec($ch);
    curl_close($ch);
    if (!$resp) {
        return null;
    }
    $decoded = json_decode($resp, true);
    return $decoded['access_token'] ?? null;
}

function sendFcmPushToTokens(array $tokens, string $alertType, string $title, string $body): void {
    if (empty($tokens) || !file_exists(FIREBASE_SERVICE_ACCOUNT_PATH)) {
        return;
    }
    $sa = json_decode((string) file_get_contents(FIREBASE_SERVICE_ACCOUNT_PATH), true);
    if (!is_array($sa) || empty($sa['project_id']) || empty($sa['private_key']) || empty($sa['client_email'])) {
        return;
    }
    $accessToken = getFirebaseAccessToken($sa);
    if (!$accessToken) {
        return;
    }

    $endpoint = 'https://fcm.googleapis.com/v1/projects/' . $sa['project_id'] . '/messages:send';
    $androidConfig = $alertType === 'SALON_WORKER'
        ? [
            'priority' => 'NORMAL',
            'notification' => [
                'channel_id' => 'apnofix_salon_worker_sms_alerts',
            ],
        ]
        : [
            'priority' => 'HIGH',
        ];
    foreach ($tokens as $token) {
        $payload = json_encode([
            'message' => [
                'token' => $token,
                'notification' => [
                    'title' => $title,
                    'body' => $body,
                ],
                'data' => [
                    'alert_type' => $alertType,
                    'title' => $title,
                    'body' => $body,
                ],
                'android' => $androidConfig,
            ],
        ]);
        $ch = curl_init($endpoint);
        curl_setopt_array($ch, [
            CURLOPT_POST => true,
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_TIMEOUT => 6,
            CURLOPT_HTTPHEADER => [
                'Authorization: Bearer ' . $accessToken,
                'Content-Type: application/json',
            ],
            CURLOPT_POSTFIELDS => $payload,
        ]);
        curl_exec($ch);
        curl_close($ch);
    }
}

function sendOptionalSms(string $phone10, string $message): void {
    if (SMS_WEBHOOK_URL === '' || $phone10 === '' || $message === '') {
        return;
    }
    $ch = curl_init(SMS_WEBHOOK_URL);
    curl_setopt_array($ch, [
        CURLOPT_POST => true,
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_TIMEOUT => 5,
        CURLOPT_HTTPHEADER => ['Content-Type: application/json'],
        CURLOPT_POSTFIELDS => json_encode([
            'phone' => $phone10,
            'message' => $message,
        ]),
    ]);
    curl_exec($ch);
    curl_close($ch);
}
