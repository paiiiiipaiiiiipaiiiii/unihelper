<?php
declare(strict_types=1);

require_once __DIR__ . '/db.php';

function setupCorsAndHeaders(): void
{
    header('Access-Control-Allow-Origin: *');
    header('Access-Control-Allow-Methods: GET, POST, PUT, PATCH, DELETE, OPTIONS');
    header('Access-Control-Allow-Headers: Content-Type, Authorization');

    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'OPTIONS') {
        http_response_code(204);
        exit;
    }
}

function sendJson(array $data, int $statusCode = 200): never
{
    http_response_code($statusCode);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function sendError(string $message, int $statusCode = 400, array $details = []): never
{
    $payload = [
        'success' => false,
        'error' => $message,
    ];
    if ($details !== []) {
        $payload['details'] = $details;
    }
    sendJson($payload, $statusCode);
}

function getJsonBody(): array
{
    $raw = file_get_contents('php://input');
    if ($raw === false || trim($raw) === '') {
        return [];
    }
    $decoded = json_decode($raw, true);
    if (!is_array($decoded)) {
        sendError('Некорректный JSON в теле запроса.', 400);
    }
    return $decoded;
}

function requireMethod(string ...$allowed): string
{
    $method = strtoupper($_SERVER['REQUEST_METHOD'] ?? 'GET');
    if (!in_array($method, $allowed, true)) {
        sendError('Метод не поддерживается.', 405);
    }
    return $method;
}

function cleanString(mixed $value, int $maxLength = 255): string
{
    $str = trim((string)($value ?? ''));
    if (mb_strlen($str) > $maxLength) {
        $str = mb_substr($str, 0, $maxLength);
    }
    return $str;
}

function getBearerToken(): ?string
{
    $header = $_SERVER['HTTP_AUTHORIZATION'] ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION'] ?? '';
    if ($header === '' && function_exists('apache_request_headers')) {
        $headers = apache_request_headers();
        foreach ($headers as $key => $val) {
            if (strcasecmp((string)$key, 'Authorization') === 0) {
                $header = (string)$val;
                break;
            }
        }
    }

    if (preg_match('/^Bearer\s+([A-Fa-f0-9]{64})$/', trim($header), $matches)) {
        return $matches[1];
    }
    return null;
}

function createAuthToken(PDO $pdo, int $userId): string
{
    $config = require __DIR__ . '/config.php';
    $plainToken = bin2hex(random_bytes(32));
    $tokenHash = hash('sha256', $plainToken);
    $expiresAt = (new DateTimeImmutable('+' . (int)$config['token_ttl_days'] . ' days'))
        ->format('Y-m-d H:i:s');

    $stmt = $pdo->prepare(
        'INSERT INTO user_tokens (user_id, token_hash, expires_at) VALUES (?, ?, ?)'
    );
    $stmt->execute([$userId, $tokenHash, $expiresAt]);

    return $plainToken;
}

function getOptionalAuthUser(PDO $pdo): ?array
{
    $token = getBearerToken();
    if ($token === null) {
        return null;
    }

    $tokenHash = hash('sha256', $token);
    $stmt = $pdo->prepare(
        'SELECT u.id, u.full_name, u.university, u.faculty, u.group_name, u.course,
                u.email, u.role, u.is_blocked, u.created_at
         FROM user_tokens t
         INNER JOIN users u ON u.id = t.user_id
         WHERE t.token_hash = ? AND t.expires_at > NOW()
         LIMIT 1'
    );
    $stmt->execute([$tokenHash]);
    $user = $stmt->fetch();

    if (!$user) {
        return null;
    }
    if ((int)$user['is_blocked'] === 1) {
        sendError('Ваш аккаунт заблокирован администратором.', 403);
    }

    return formatUserRow($user);
}

function requireAuth(PDO $pdo): array
{
    $user = getOptionalAuthUser($pdo);
    if ($user === null) {
        sendError('Требуется авторизация (недействительный или отсутствующий токен).', 401);
    }
    return $user;
}

function requireAdmin(PDO $pdo): array
{
    $user = requireAuth($pdo);
    if ($user['role'] !== 'admin') {
        sendError('Доступ запрещён: требуются права администратора.', 403);
    }
    return $user;
}

function formatUserRow(array $row): array
{
    return [
        'id' => (int)$row['id'],
        'full_name' => $row['full_name'],
        'university' => $row['university'],
        'faculty' => $row['faculty'],
        'group_name' => $row['group_name'],
        'course' => (int)$row['course'],
        'email' => $row['email'],
        'role' => $row['role'],
        'is_blocked' => (bool)$row['is_blocked'],
        'created_at' => $row['created_at'] ?? null,
    ];
}