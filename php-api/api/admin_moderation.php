<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
$method = requireMethod('GET', 'POST', 'PATCH');
$pdo = getDb();
$admin = requireAdmin($pdo);
$config = require __DIR__ . '/../config.php';

if ($method === 'GET') {
    $status = cleanString($_GET['status'] ?? 'pending', 20);
    $params = [];
    $whereSql = '';
    if (in_array($status, ['pending', 'resolved', 'rejected'], true)) {
        $whereSql = 'WHERE r.status = ?';
        $params[] = $status;
    }

    $sql = "SELECT r.id, r.reporter_id, rep.full_name AS reporter_name,
                   r.target_type, r.target_id, r.reason, r.comment,
                   r.status, r.admin_note, r.created_at, r.reviewed_at,
                   m.title AS material_title, m.uploader_id AS material_uploader_id,
                   tu.full_name AS target_user_name, tu.email AS target_user_email, tu.is_blocked AS target_user_blocked
            FROM reports r
            INNER JOIN users rep ON rep.id = r.reporter_id
            LEFT JOIN materials m ON r.target_type = 'material' AND m.id = r.target_id
            LEFT JOIN users tu ON r.target_type = 'user' AND tu.id = r.target_id
            $whereSql
            ORDER BY r.created_at DESC
            LIMIT 100";

    $stmt = $pdo->prepare($sql);
    $stmt->execute($params);

    $items = array_map(static function (array $row): array {
        $targetSummary = $row['target_type'] === 'material'
            ? ($row['material_title'] ? 'Материал: ' . $row['material_title'] : 'Материал (удалён)')
            : ($row['target_user_name'] ? 'Пользователь: ' . $row['target_user_name'] . ' (' . $row['target_user_email'] . ')' : 'Пользователь');

        return [
            'id' => (int)$row['id'],
            'reporter_id' => (int)$row['reporter_id'],
            'reporter_name' => $row['reporter_name'],
            'target_type' => $row['target_type'],
            'target_id' => (int)$row['target_id'],
            'target_summary' => $targetSummary,
            'reason' => $row['reason'],
            'comment' => $row['comment'],
            'status' => $row['status'],
            'admin_note' => $row['admin_note'],
            'created_at' => $row['created_at'],
            'reviewed_at' => $row['reviewed_at'],
        ];
    }, $stmt->fetchAll());

    sendJson([
        'success' => true,
        'count' => count($items),
        'items' => $items,
    ]);
}

$body = getJsonBody();
$reportId  = filter_var($body['report_id'] ?? null, FILTER_VALIDATE_INT);
$action    = cleanString($body['action'] ?? '', 40);
$adminNote = cleanString($body['admin_note'] ?? '', 500);

$allowedActions = ['resolve_only', 'resolve_delete_material', 'resolve_block_user', 'reject'];
if ($reportId === false || $reportId <= 0) {
    sendError('Укажите корректный report_id.', 422);
}
if (!in_array($action, $allowedActions, true)) {
    sendError('Недопустимое действие модерации.', 422);
}

$stmt = $pdo->prepare('SELECT * FROM reports WHERE id = ? LIMIT 1');
$stmt->execute([$reportId]);
$report = $stmt->fetch();
if (!$report) {
    sendError('Жалоба не найдена.', 404);
}

$fileToDelete = null;
$newStatus = $action === 'reject' ? 'rejected' : 'resolved';

$pdo->beginTransaction();
try {
    if ($action === 'resolve_delete_material' && $report['target_type'] === 'material') {
        $matStmt = $pdo->prepare('SELECT stored_filename FROM materials WHERE id = ? LIMIT 1');
        $matStmt->execute([(int)$report['target_id']]);
        $mat = $matStmt->fetch();
        if ($mat) {
            $fileToDelete = $config['upload']['dir'] . '/' . basename($mat['stored_filename']);
            $delMat = $pdo->prepare('DELETE FROM materials WHERE id = ?');
            $delMat->execute([(int)$report['target_id']]);
        }
    }

    if ($action === 'resolve_block_user') {
        $userIdToBlock = null;
        if ($report['target_type'] === 'user') {
            $userIdToBlock = (int)$report['target_id'];
        } else {
            $matOwnerStmt = $pdo->prepare('SELECT uploader_id FROM materials WHERE id = ? LIMIT 1');
            $matOwnerStmt->execute([(int)$report['target_id']]);
            $owner = $matOwnerStmt->fetch();
            if ($owner) {
                $userIdToBlock = (int)$owner['uploader_id'];
            }
        }

        if ($userIdToBlock !== null && $userIdToBlock !== $admin['id']) {
            $blockStmt = $pdo->prepare('UPDATE users SET is_blocked = 1 WHERE id = ? AND role <> "admin"');
            $blockStmt->execute([$userIdToBlock]);

            $revokeStmt = $pdo->prepare('DELETE FROM user_tokens WHERE user_id = ?');
            $revokeStmt->execute([$userIdToBlock]);
        }
    }

    $updStmt = $pdo->prepare(
        'UPDATE reports
         SET status = ?, admin_note = ?, reviewed_by = ?, reviewed_at = NOW()
         WHERE id = ?'
    );
    $updStmt->execute([$newStatus, $adminNote !== '' ? $adminNote : null, $admin['id'], $reportId]);

    $pdo->commit();
} catch (Throwable $e) {
    if ($pdo->inTransaction()) {
        $pdo->rollBack();
    }
    throw $e;
}

if ($fileToDelete !== null && is_file($fileToDelete)) {
    @unlink($fileToDelete);
}

sendJson([
    'success' => true,
    'report_id' => $reportId,
    'status' => $newStatus,
    'action' => $action,
]);