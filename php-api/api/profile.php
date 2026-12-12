<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
$method = requireMethod('GET', 'PUT', 'POST');
$pdo = getDb();
$user = requireAuth($pdo);

if ($method === 'GET') {
    sendJson([
        'success' => true,
        'user' => $user,
    ]);
}

$body = getJsonBody();
$fullName   = cleanString($body['full_name'] ?? $user['full_name'], 150);
$university = cleanString($body['university'] ?? $user['university'], 150);
$faculty    = cleanString($body['faculty'] ?? $user['faculty'], 150);
$groupName  = cleanString($body['group_name'] ?? $user['group_name'], 60);
$course     = filter_var($body['course'] ?? $user['course'], FILTER_VALIDATE_INT);

$errors = [];
if (mb_strlen($fullName) < 3) {
    $errors['full_name'] = 'ФИО должно содержать минимум 3 символа.';
}
if ($university === '') {
    $errors['university'] = 'Укажите университет или колледж.';
}
if ($faculty === '') {
    $errors['faculty'] = 'Укажите факультет.';
}
if ($groupName === '') {
    $errors['group_name'] = 'Укажите группу.';
}
if ($course === false || $course < 1 || $course > 6) {
    $errors['course'] = 'Курс должен быть от 1 до 6.';
}
if ($errors !== []) {
    sendError('Ошибка валидации профиля.', 422, $errors);
}

$stmt = $pdo->prepare(
    'UPDATE users
     SET full_name = ?, university = ?, faculty = ?, group_name = ?, course = ?
     WHERE id = ?'
);
$stmt->execute([$fullName, $university, $faculty, $groupName, $course, $user['id']]);

$updatedStmt = $pdo->prepare(
    'SELECT id, full_name, university, faculty, group_name, course, email, role, is_blocked, created_at
     FROM users WHERE id = ?'
);
$updatedStmt->execute([$user['id']]);

sendJson([
    'success' => true,
    'user' => formatUserRow($updatedStmt->fetch()),
]);