<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
requireMethod('POST');

$pdo = getDb();
$user = requireAuth($pdo);
$body = getJsonBody();

$materialId = filter_var($body['material_id'] ?? null, FILTER_VALIDATE_INT);
$rating     = filter_var($body['rating'] ?? null, FILTER_VALIDATE_INT);

if ($materialId === false || $materialId <= 0) {
    sendError('Укажите корректный material_id.', 422);
}
if ($rating === false || $rating < 1 || $rating > 5) {
    sendError('Оценка должна быть целым числом от 1 до 5.', 422);
}

$checkMat = $pdo->prepare('SELECT id FROM materials WHERE id = ? LIMIT 1');
$checkMat->execute([$materialId]);
if (!$checkMat->fetch()) {
    sendError('Учебный материал не найден.', 404);
}

$pdo->beginTransaction();
try {
    $upsertStmt = $pdo->prepare(
        'INSERT INTO material_ratings (material_id, user_id, rating)
         VALUES (?, ?, ?)
         ON DUPLICATE KEY UPDATE rating = VALUES(rating)'
    );
    $upsertStmt->execute([$materialId, $user['id'], $rating]);

    $statsStmt = $pdo->prepare(
        'SELECT COALESCE(ROUND(AVG(rating), 2), 0.00) AS avg_rating,
                COUNT(*) AS ratings_count
         FROM material_ratings
         WHERE material_id = ?'
    );
    $statsStmt->execute([$materialId]);
    $stats = $statsStmt->fetch();

    $avgRating = (float)$stats['avg_rating'];
    $ratingsCount = (int)$stats['ratings_count'];

    $updateMat = $pdo->prepare(
        'UPDATE materials SET avg_rating = ?, ratings_count = ? WHERE id = ?'
    );
    $updateMat->execute([$avgRating, $ratingsCount, $materialId]);

    $pdo->commit();
} catch (Throwable $e) {
    if ($pdo->inTransaction()) {
        $pdo->rollBack();
    }
    throw $e;
}

sendJson([
    'success' => true,
    'material_id' => $materialId,
    'my_rating' => $rating,
    'avg_rating' => $avgRating,
    'ratings_count' => $ratingsCount,
]);