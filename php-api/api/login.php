<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
requireMethod('POST');

$pdo = getDb();
$body = getJsonBody();

$email    = mb_strtolower(cleanString($body['email'] ?? '', 190));
$password = (string)($body['password'] ?? '');

if (!filter_var($email, FILTER_VALIDATE_EMAIL) || $password === '') {
    sendError('Введите корректный email и пароль.', 422);
}

$stmt = $pdo->prepare(
    'SELECT id, full_name, university, faculty, group_name, course, email, password_hash, role, is_blocked, created_at
     FROM users WHERE email = ? LIMIT 1'
);
$stmt->execute([$email]);
$row = $stmt->fetch();

if (!$row || !password_verify($password, $row['password_hash'])) {
    sendError('Неверный email или пароль.', 401);
}

if ((int)$row['is_blocked'] === 1) {
    sendError('Аккаунт заблокирован администратором.', 403);
}

if (password_needs_rehash($row['password_hash'], PASSWORD_DEFAULT)) {
    $newHash = password_hash($password, PASSWORD_DEFAULT);
    $rehashStmt = $pdo->prepare('UPDATE users SET password_hash = ? WHERE id = ?');
    $rehashStmt->execute([$newHash, (int)$row['id']]);
}

$token = createAuthToken($pdo, (int)$row['id']);

sendJson([
    'success' => true,
    'token' => $token,
    'user' => formatUserRow($row),
]);