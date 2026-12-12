<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
$method = requireMethod('GET', 'POST');
$pdo = getDb();

if ($method === 'GET') {
    $targetType  = cleanString($_GET['target_type'] ?? '', 20);
    $university  = cleanString($_GET['university'] ?? '', 150);
    $teacherName = cleanString($_GET['teacher_name'] ?? '', 150);
    $q           = cleanString($_GET['q'] ?? '', 120);

    $where = [];
    $params = [];

    if ($targetType === 'university' || $targetType === 'teacher') {
        $where[] = 'r.target_type = ?';
        $params[] = $targetType;
    }
    if ($university !== '') {
        $where[] = 'r.university LIKE ?';
        $params[] = '%' . $university . '%';
    }
    if ($teacherName !== '') {
        $where[] = 'r.teacher_name LIKE ?';
        $params[] = '%' . $teacherName . '%';
    }
    if ($q !== '') {
        $where[] = '(r.university LIKE ? OR r.teacher_name LIKE ? OR r.comment LIKE ?)';
        $like = '%' . $q . '%';
        array_push($params, $like, $like, $like);
    }

    $whereSql = $where !== [] ? 'WHERE ' . implode(' AND ', $where) : '';

    $stmt = $pdo->prepare(
        "SELECT r.id, r.user_id, u.full_name AS author_name, r.target_type,
                r.university, r.teacher_name, r.rating, r.comment, r.created_at
         FROM reviews r
         INNER JOIN users u ON u.id = r.user_id
         $whereSql
         ORDER BY r.created_at DESC
         LIMIT 100"
    );
    $stmt->execute($params);
    $rows = $stmt->fetchAll();

    $sum = 0;
    $items = array_map(static function (array $row) use (&$sum): array {
        $r = (int)$row['rating'];
        $sum += $r;
        return [
            'id' => (int)$row['id'],
            'user_id' => (int)$row['user_id'],
            'author_name' => $row['author_name'],
            'target_type' => $row['target_type'],
            'university' => $row['university'],
            'teacher_name' => $row['teacher_name'],
            'rating' => $r,
            'comment' => $row['comment'],
            'created_at' => $row['created_at'],
        ];
    }, $rows);

    $count = count($items);
    sendJson([
        'success' => true,
        'count' => $count,
        'average_rating' => $count > 0 ? round($sum / $count, 2) : 0.0,
        'items' => $items,
    ]);
}

$user = requireAuth($pdo);
$body = getJsonBody();

$targetType  = cleanString($body['target_type'] ?? '', 20);
$university  = cleanString($body['university'] ?? '', 150);
$teacherName = cleanString($body['teacher_name'] ?? '', 150);
$rating      = filter_var($body['rating'] ?? null, FILTER_VALIDATE_INT);
$comment     = cleanString($body['comment'] ?? '', 2000);

$errors = [];
if (!in_array($targetType, ['university', 'teacher'], true)) {
    $errors['target_type'] = 'target_type должен быть university или teacher.';
}
if ($university === '') {
    $errors['university'] = 'Укажите университет или колледж.';
}
if ($targetType === 'teacher' && $teacherName === '') {
    $errors['teacher_name'] = 'Для отзыва о преподавателе укажите его ФИО.';
}
if ($rating === false || $rating < 1 || $rating > 5) {
    $errors['rating'] = 'Оценка должна быть от 1 до 5.';
}
if (mb_strlen($comment) < 5) {
    $errors['comment'] = 'Отзыв должен содержать минимум 5 символов.';
}
if ($errors !== []) {
    sendError('Ошибка валидации отзыва.', 422, $errors);
}

$teacherValue = $targetType === 'teacher' ? $teacherName : null;

$stmt = $pdo->prepare(
    'INSERT INTO reviews (user_id, target_type, university, teacher_name, rating, comment)
     VALUES (?, ?, ?, ?, ?, ?)'
);
$stmt->execute([$user['id'], $targetType, $university, $teacherValue, $rating, $comment]);

$reviewId = (int)$pdo->lastInsertId();
sendJson([
    'success' => true,
    'review' => [
        'id' => $reviewId,
        'user_id' => $user['id'],
        'author_name' => $user['full_name'],
        'target_type' => $targetType,
        'university' => $university,
        'teacher_name' => $teacherValue,
        'rating' => $rating,
        'comment' => $comment,
    ],
], 201);