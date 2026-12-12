<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
requireMethod('POST');

$pdo = getDb();
$body = getJsonBody();

$fullName   = cleanString($body['full_name'] ?? '', 150);
$university = cleanString($body['university'] ?? '', 150);
$faculty    = cleanString($body['faculty'] ?? '', 150);
$groupName  = cleanString($body['group_name'] ?? '', 60);
$course     = filter_var($body['course'] ?? null, FILTER_VALIDATE_INT);
$email      = mb_strtolower(cleanString($body['email'] ?? '', 190));
$password   = (string)($body['password'] ?? '');

$errors = [];
if (mb_strlen($fullName) < 3) {
    $errors['full_name'] = 'Укажите корректное ФИО (минимум 3 символа).';
}
if ($university === '') {
    $errors['university'] = 'Укажите университет или колледж.';
}
if ($faculty === '') {
    $errors['faculty'] = 'Укажите факультет/отделение.';
}
if ($groupName === '') {
    $errors['group_name'] = 'Укажите учебную группу.';
}
if ($course === false || $course < 1 || $course > 6) {
    $errors['course'] = 'Курс должен быть числом от 1 до 6.';
}
if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
    $errors['email'] = 'Некорректный формат email.';
}
if (mb_strlen($password) < 6) {
    $errors['password'] = 'Пароль должен содержать минимум 6 символов.';
}

if ($errors !== []) {
    sendError('Ошибка валидации данных.', 422, $errors);
}

$checkStmt = $pdo->prepare('SELECT id FROM users WHERE email = ? LIMIT 1');
$checkStmt->execute([$email]);
if ($checkStmt->fetch()) {
    sendError('Пользователь с таким email уже зарегистрирован.', 409);
}

$passwordHash = password_hash($password, PASSWORD_DEFAULT);

$insertStmt = $pdo->prepare(
    'INSERT INTO users (full_name, university, faculty, group_name, course, email, password_hash, role)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?)'
);
$insertStmt->execute([
    $fullName,
    $university,
    $faculty,
    $groupName,
    $course,
    $email,
    $passwordHash,
    'student', //
]);

$userId = (int)$pdo->lastInsertId();
$token = createAuthToken($pdo, $userId);

$userStmt = $pdo->prepare(
    'SELECT id, full_name, university, faculty, group_name, course, email, role, is_blocked, created_at
     FROM users WHERE id = ?'
);
$userStmt->execute([$userId]);
$user = formatUserRow($userStmt->fetch());

sendJson([
    'success' => true,
    'token' => $token,
    'user' => $user,
], 201);