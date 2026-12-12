<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
$method = requireMethod('POST', 'PUT', 'DELETE');
$pdo = getDb();
$admin = requireAdmin($pdo);

if ($method === 'DELETE') {
    $body = getJsonBody();
    $id = filter_var($_GET['id'] ?? ($body['id'] ?? null), FILTER_VALIDATE_INT);
    if ($id === false || $id <= 0) {
        sendError('Укажите корректный id занятия для удаления.', 422);
    }

    $stmt = $pdo->prepare('DELETE FROM schedules WHERE id = ?');
    $stmt->execute([$id]);
    if ($stmt->rowCount() === 0) {
        sendError('Запись расписания не найдена.', 404);
    }

    sendJson([
        'success' => true,
        'message' => 'Занятие удалено из расписания.',
    ]);
}

$body = getJsonBody();
$id         = filter_var($body['id'] ?? ($_GET['id'] ?? null), FILTER_VALIDATE_INT);
$university = cleanString($body['university'] ?? '', 150);
$faculty    = cleanString($body['faculty'] ?? '', 150);
$groupName  = cleanString($body['group_name'] ?? '', 60);
$dayOfWeek  = filter_var($body['day_of_week'] ?? null, FILTER_VALIDATE_INT);
$pairNumber = filter_var($body['pair_number'] ?? null, FILTER_VALIDATE_INT);
$startTime  = cleanString($body['start_time'] ?? '', 8);
$endTime    = cleanString($body['end_time'] ?? '', 8);
$subject    = cleanString($body['subject'] ?? '', 180);
$teacher    = cleanString($body['teacher_name'] ?? '', 150);
$room       = cleanString($body['room'] ?? '', 60);
$lessonType = cleanString($body['lesson_type'] ?? 'lecture', 20);
$weekType   = cleanString($body['week_type'] ?? 'all', 10);

$errors = [];
if ($method === 'PUT' && ($id === false || $id <= 0)) {
    $errors['id'] = 'Для обновления укажите корректный id.';
}
if ($university === '') $errors['university'] = 'Укажите университет/колледж.';
if ($faculty === '') $errors['faculty'] = 'Укажите факультет.';
if ($groupName === '') $errors['group_name'] = 'Укажите группу.';
if ($dayOfWeek === false || $dayOfWeek < 1 || $dayOfWeek > 7) {
    $errors['day_of_week'] = 'День недели должен быть от 1 до 7.';
}
if ($pairNumber === false || $pairNumber < 1 || $pairNumber > 8) {
    $errors['pair_number'] = 'Номер пары должен быть от 1 до 8.';
}
if (!preg_match('/^\d{2}:\d{2}(:\d{2})?$/', $startTime)) {
    $errors['start_time'] = 'Время начала в формате HH:MM.';
}
if (!preg_match('/^\d{2}:\d{2}(:\d{2})?$/', $endTime)) {
    $errors['end_time'] = 'Время окончания в формате HH:MM.';
}
if ($subject === '') $errors['subject'] = 'Укажите предмет.';
if ($teacher === '') $errors['teacher_name'] = 'Укажите преподавателя.';
if ($room === '') $errors['room'] = 'Укажите аудиторию.';
if (!in_array($lessonType, ['lecture', 'practice', 'lab', 'seminar'], true)) {
    $errors['lesson_type'] = 'Недопустимый тип занятия.';
}
if (!in_array($weekType, ['all', 'odd', 'even'], true)) {
    $errors['week_type'] = 'week_type должен быть all, odd или even.';
}

if ($errors !== []) {
    sendError('Ошибка валидации расписания.', 422, $errors);
}

$startSql = strlen($startTime) === 5 ? $startTime . ':00' : $startTime;
$endSql   = strlen($endTime) === 5 ? $endTime . ':00' : $endTime;

if ($method === 'POST') {
    $stmt = $pdo->prepare(
        'INSERT INTO schedules
         (university, faculty, group_name, day_of_week, pair_number, start_time, end_time,
          subject, teacher_name, room, lesson_type, week_type, created_by)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)'
    );
    $stmt->execute([
        $university, $faculty, $groupName, $dayOfWeek, $pairNumber,
        $startSql, $endSql, $subject, $teacher, $room, $lessonType, $weekType, $admin['id'],
    ]);

    $createdId = (int)$pdo->lastInsertId();
    $getStmt = $pdo->prepare(
        'SELECT id, university, faculty, group_name, day_of_week, pair_number,
                TIME_FORMAT(start_time, "%H:%i") AS start_time,
                TIME_FORMAT(end_time, "%H:%i") AS end_time,
                subject, teacher_name, room, lesson_type, week_type, updated_at
         FROM schedules WHERE id = ?'
    );
    $getStmt->execute([$createdId]);

    sendJson([
        'success' => true,
        'item' => $getStmt->fetch(),
    ], 201);
}

$stmt = $pdo->prepare(
    'UPDATE schedules
     SET university = ?, faculty = ?, group_name = ?, day_of_week = ?, pair_number = ?,
         start_time = ?, end_time = ?, subject = ?, teacher_name = ?, room = ?,
         lesson_type = ?, week_type = ?
     WHERE id = ?'
);
$stmt->execute([
    $university, $faculty, $groupName, $dayOfWeek, $pairNumber,
    $startSql, $endSql, $subject, $teacher, $room, $lessonType, $weekType, $id,
]);

if ($stmt->rowCount() === 0) {
    $existsStmt = $pdo->prepare('SELECT id FROM schedules WHERE id = ?');
    $existsStmt->execute([$id]);
    if (!$existsStmt->fetch()) {
        sendError('Запись расписания не найдена.', 404);
    }
}

$getStmt = $pdo->prepare(
    'SELECT id, university, faculty, group_name, day_of_week, pair_number,
            TIME_FORMAT(start_time, "%H:%i") AS start_time,
            TIME_FORMAT(end_time, "%H:%i") AS end_time,
            subject, teacher_name, room, lesson_type, week_type, updated_at
     FROM schedules WHERE id = ?'
);
$getStmt->execute([$id]);

sendJson([
    'success' => true,
    'item' => $getStmt->fetch(),
]);