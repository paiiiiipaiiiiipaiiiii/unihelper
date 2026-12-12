<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
$method = requireMethod('GET', 'POST');
$pdo = getDb();
$user = requireAuth($pdo);

if ($method === 'GET') {
    $stmt = $pdo->prepare(
        'SELECT id, target_type, target_id, reason, comment, status, admin_note, created_at, reviewed_at
         FROM reports
         WHERE reporter_id = ?
         ORDER BY created_at DESC'
    );
    $stmt->execute([$user['id']]);
    sendJson([
        'success' => true,
        'items' => $stmt->fetchAll(),
    ]);
}

$body = getJsonBody();
$targetType = cleanString($body['target_type'] ?? '', 20);
$targetId   = filter_var($body['target_id'] ?? null, FILTER_VALIDATE_INT);
$reason     = cleanString($body['reason'] ?? '', 30);
$comment    = cleanString($body['comment'] ?? '', 1500);

$allowedReasons = ['spam', 'plagiarism', 'inappropriate', 'wrong_info', 'abuse', 'other'];
$errors = [];

if (!in_array($targetType, ['material', 'user'], true)) {
    $errors['target_type'] = 'target_type должен быть material или user.';
}
if ($targetId === false || $targetId <= 0) {
    $errors['target_id'] = 'Укажите корректный target_id.';
}
if (!in_array($reason, $allowedReasons, true)) {
    $errors['reason'] = 'Некорректная причина жалобы.';
}
if (mb_strlen($comment) < 5) {
    $errors['comment'] = 'Опишите причину жалобы (минимум 5 символов).';
}
if ($errors !== []) {
    sendError('Ошибка валидации жалобы.', 422, $errors);
}

if ($targetType === 'user' && $targetId === $user['id']) {
    sendError('Нельзя отправить жалобу на самого себя.', 422);
}

if ($targetType === 'material') {
    $check = $pdo->prepare('SELECT id FROM materials WHERE id = ? LIMIT 1');
} else {
    $check = $pdo->prepare('SELECT id FROM users WHERE id = ? LIMIT 1');
}
$check->execute([$targetId]);
if (!$check->fetch()) {
    sendError('Объект жалобы не найден.', 404);
}

// Защита от повторной жалобы
$dupStmt = $pdo->prepare(
    'SELECT id FROM reports
     WHERE reporter_id = ? AND target_type = ? AND target_id = ? AND status = "pending"
     LIMIT 1'
);
$dupStmt->execute([$user['id'], $targetType, $targetId]);
if ($dupStmt->fetch()) {
    sendError('Ваша жалоба на этот объект уже находится на рассмотрении.', 409);
}

$stmt = $pdo->prepare(
    'INSERT INTO reports (reporter_id, target_type, target_id, reason, comment)
     VALUES (?, ?, ?, ?, ?)'
);
$stmt->execute([$user['id'], $targetType, $targetId, $reason, $comment]);

sendJson([
    'success' => true,
    'report_id' => (int)$pdo->lastInsertId(),
    'status' => 'pending',
    'message' => 'Жалоба отправлена на модерацию.',
], 201);