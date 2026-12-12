<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
requireMethod('POST');

$pdo = getDb();
$token = getBearerToken();
if ($token !== null) {
    $stmt = $pdo->prepare('DELETE FROM user_tokens WHERE token_hash = ?');
    $stmt->execute([hash('sha256', $token)]);
}

sendJson([
    'success' => true,
    'message' => 'Выход выполнен успешно.',
]);