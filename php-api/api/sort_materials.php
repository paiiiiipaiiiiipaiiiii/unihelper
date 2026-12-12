<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
requireMethod('GET');

$pdo = getDb();
$currentUser = getOptionalAuthUser($pdo);

$groupBy   = cleanString($_GET['group_by'] ?? 'direction', 20); // direction | university | none
$sortBy    = cleanString($_GET['sort_by'] ?? 'rating', 20);     // rating | date | title | university | direction
$order     = strtoupper(cleanString($_GET['order'] ?? 'DESC', 4)) === 'ASC' ? 'ASC' : 'DESC';
$university = cleanString($_GET['university'] ?? '', 150);
$direction  = cleanString($_GET['direction'] ?? '', 150);

if (!in_array($groupBy, ['direction', 'university', 'none'], true)) {
    sendError('Параметр group_by должен быть direction, university или none.', 422);
}

$orderMap = [
    'rating'     => "m.avg_rating $order, m.ratings_count $order, m.created_at DESC",
    'date'       => "m.created_at $order",
    'title'      => "m.title $order",
    'university' => "m.university $order, m.avg_rating DESC",
    'direction'  => "m.direction $order, m.avg_rating DESC",
];
if (!isset($orderMap[$sortBy])) {
    sendError('Параметр sort_by должен быть rating, date, title, university или direction.', 422);
}

$where = [];
$params = [];
if ($university !== '') {
    $where[] = 'm.university = ?';
    $params[] = $university;
}
if ($direction !== '') {
    $where[] = 'm.direction = ?';
    $params[] = $direction;
}
$whereSql = $where !== [] ? 'WHERE ' . implode(' AND ', $where) : '';
$userIdParam = $currentUser ? (int)$currentUser['id'] : 0;

$sql = "SELECT m.id, m.title, m.description, m.material_author, m.uploader_id,
               u.full_name AS uploader_name, m.university, m.direction,
               m.file_type, m.original_filename, m.file_size,
               m.avg_rating, m.ratings_count, m.created_at,
               mr.rating AS my_rating
        FROM materials m
        INNER JOIN users u ON u.id = m.uploader_id
        LEFT JOIN material_ratings mr ON mr.material_id = m.id AND mr.user_id = ?
        $whereSql
        ORDER BY {$orderMap[$sortBy]}";

$stmt = $pdo->prepare($sql);
$stmt->execute(array_merge([$userIdParam], $params));
$rows = $stmt->fetchAll();

$items = [];
$groups = [];

foreach ($rows as $row) {
    $item = [
        'id' => (int)$row['id'],
        'title' => $row['title'],
        'description' => $row['description'],
        'material_author' => $row['material_author'],
        'uploader_id' => (int)$row['uploader_id'],
        'uploader_name' => $row['uploader_name'],
        'university' => $row['university'],
        'direction' => $row['direction'],
        'file_type' => $row['file_type'],
        'original_filename' => $row['original_filename'],
        'file_size' => (int)$row['file_size'],
        'avg_rating' => (float)$row['avg_rating'],
        'ratings_count' => (int)$row['ratings_count'],
        'my_rating' => $row['my_rating'] !== null ? (int)$row['my_rating'] : null,
        'download_url' => '/api/materials.php?download_id=' . (int)$row['id'],
        'created_at' => $row['created_at'],
    ];
    $items[] = $item;

    if ($groupBy !== 'none') {
        $groupKey = $row[$groupBy];
        if (!isset($groups[$groupKey])) {
            $groups[$groupKey] = [
                'group_name' => $groupKey,
                'count' => 0,
                'items' => [],
            ];
        }
        $groups[$groupKey]['count']++;
        $groups[$groupKey]['items'][] = $item;
    }
}

$metaUniv = $pdo->query('SELECT DISTINCT university FROM materials ORDER BY university ASC')->fetchAll(PDO::FETCH_COLUMN);
$metaDir  = $pdo->query('SELECT DISTINCT direction FROM materials ORDER BY direction ASC')->fetchAll(PDO::FETCH_COLUMN);

sendJson([
    'success' => true,
    'group_by' => $groupBy,
    'sort_by' => $sortBy,
    'order' => $order,
    'total' => count($items),
    'groups' => $groupBy === 'none' ? [] : array_values($groups),
    'items' => $items,
    'available_filters' => [
        'universities' => $metaUniv,
        'directions' => $metaDir,
    ],
]);