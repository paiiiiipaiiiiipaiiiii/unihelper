<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
requireMethod('GET');

$pdo = getDb();
$user = getOptionalAuthUser($pdo);
$mode = cleanString($_GET['mode'] ?? '', 30);

if ($mode === 'filters') {
    $stmt = $pdo->query(
        'SELECT DISTINCT university, faculty, group_name
         FROM schedules
         ORDER BY university ASC, group_name ASC'
    );
    $rows = $stmt->fetchAll();

    $universities = [];
    foreach ($rows as $row) {
        $univ = $row['university'];
        if (!isset($universities[$univ])) {
            $universities[$univ] = [];
        }
        $universities[$univ][] = [
            'faculty' => $row['faculty'],
            'group_name' => $row['group_name'],
        ];
    }

    sendJson([
        'success' => true,
        'universities' => $universities,
    ]);
}

$university = cleanString($_GET['university'] ?? ($user['university'] ?? ''), 150);
$groupName  = cleanString($_GET['group_name'] ?? ($user['group_name'] ?? ''), 60);
$weekType   = cleanString($_GET['week_type'] ?? '', 10);

if ($university === '' || $groupName === '') {
    sendError('Укажите university и group_name или выполните вход в профиль.', 400);
}

$sql = 'SELECT id, university, faculty, group_name, day_of_week, pair_number,
               TIME_FORMAT(start_time, "%H:%i") AS start_time,
               TIME_FORMAT(end_time, "%H:%i") AS end_time,
               subject, teacher_name, room, lesson_type, week_type, updated_at
        FROM schedules
        WHERE university = ? AND group_name = ?';
$params = [$university, $groupName];

if ($weekType === 'odd' || $weekType === 'even') {
    $sql .= ' AND (week_type = ? OR week_type = "all")';
    $params[] = $weekType;
}

$sql .= ' ORDER BY day_of_week ASC, pair_number ASC, start_time ASC';

$stmt = $pdo->prepare($sql);
$stmt->execute($params);
$items = $stmt->fetchAll();

$formatted = array_map(static function (array $row): array {
    return [
        'id' => (int)$row['id'],
        'university' => $row['university'],
        'faculty' => $row['faculty'],
        'group_name' => $row['group_name'],
        'day_of_week' => (int)$row['day_of_week'],
        'pair_number' => (int)$row['pair_number'],
        'start_time' => $row['start_time'],
        'end_time' => $row['end_time'],
        'subject' => $row['subject'],
        'teacher_name' => $row['teacher_name'],
        'room' => $row['room'],
        'lesson_type' => $row['lesson_type'],
        'week_type' => $row['week_type'],
        'updated_at' => $row['updated_at'],
    ];
}, $items);

sendJson([
    'success' => true,
    'university' => $university,
    'group_name' => $groupName,
    'count' => count($formatted),
    'items' => $formatted,
]);