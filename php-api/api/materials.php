<?php
declare(strict_types=1);

require_once __DIR__ . '/../helpers.php';

setupCorsAndHeaders();
$method = requireMethod('GET', 'POST');
$pdo = getDb();
$config = require __DIR__ . '/../config.php';

if ($method === 'GET') {
    if (isset($_GET['download_id'])) {
        $downloadId = filter_var($_GET['download_id'], FILTER_VALIDATE_INT);
        if ($downloadId === false || $downloadId <= 0) {
            sendError('Некорректный ID материала.', 400);
        }

        $stmt = $pdo->prepare(
            'SELECT original_filename, stored_filename, file_type FROM materials WHERE id = ? LIMIT 1'
        );
        $stmt->execute([$downloadId]);
        $fileRow = $stmt->fetch();

        if (!$fileRow) {
            sendError('Материал не найден.', 404);
        }

        $safeName = basename($fileRow['stored_filename']);
        $fullPath = $config['upload']['dir'] . '/' . $safeName;
        if (!is_file($fullPath)) {
            sendError('Файл отсутствует на сервере.', 404);
        }

        $mimeMap = [
            'pdf' => 'application/pdf',
            'docx' => 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
            'pptx' => 'application/vnd.openxmlformats-officedocument.presentationml.presentation',
            'zip' => 'application/zip',
        ];
        $contentType = $mimeMap[$fileRow['file_type']] ?? 'application/octet-stream';
        $downloadName = str_replace(['"', "\r", "\n"], '', $fileRow['original_filename']);

        header('Content-Type: ' . $contentType);
        header('Content-Disposition: attachment; filename="' . $downloadName . '"');
        header('Content-Length: ' . filesize($fullPath));
        readfile($fullPath);
        exit;
    }

    $currentUser = getOptionalAuthUser($pdo);
    $q          = cleanString($_GET['q'] ?? '', 120);
    $university = cleanString($_GET['university'] ?? '', 150);
    $direction  = cleanString($_GET['direction'] ?? '', 150);
    $fileType   = mb_strtolower(cleanString($_GET['file_type'] ?? '', 16));
    $limit      = max(1, min(100, (int)($_GET['limit'] ?? 30)));
    $offset     = max(0, (int)($_GET['offset'] ?? 0));

    $where = [];
    $params = [];

    if ($q !== '') {
        $where[] = '(m.title LIKE ? OR m.description LIKE ? OR m.material_author LIKE ? OR m.direction LIKE ?)';
        $like = '%' . $q . '%';
        array_push($params, $like, $like, $like, $like);
    }
    if ($university !== '') {
        $where[] = 'm.university = ?';
        $params[] = $university;
    }
    if ($direction !== '') {
        $where[] = 'm.direction = ?';
        $params[] = $direction;
    }
    if ($fileType !== '') {
        $where[] = 'm.file_type = ?';
        $params[] = $fileType;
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
            ORDER BY m.created_at DESC
            LIMIT ? OFFSET ?";

    $stmt = $pdo->prepare($sql);
    $bindIndex = 1;
    $stmt->bindValue($bindIndex++, $userIdParam, PDO::PARAM_INT);
    foreach ($params as $p) {
        $stmt->bindValue($bindIndex++, $p, PDO::PARAM_STR);
    }
    $stmt->bindValue($bindIndex++, $limit, PDO::PARAM_INT);
    $stmt->bindValue($bindIndex, $offset, PDO::PARAM_INT);
    $stmt->execute();

    $items = array_map(static function (array $row): array {
        return [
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
    }, $stmt->fetchAll());

    sendJson([
        'success' => true,
        'count' => count($items),
        'items' => $items,
    ]);
}

$user = requireAuth($pdo);

$title          = cleanString($_POST['title'] ?? '', 200);
$description    = cleanString($_POST['description'] ?? '', 3000);
$materialAuthor = cleanString($_POST['material_author'] ?? '', 150);
$university     = cleanString($_POST['university'] ?? $user['university'], 150);
$direction      = cleanString($_POST['direction'] ?? '', 150);

$errors = [];
if (mb_strlen($title) < 3) $errors['title'] = 'Название должно содержать минимум 3 символа.';
if ($description === '') $errors['description'] = 'Добавьте описание материала.';
if ($materialAuthor === '') $errors['material_author'] = 'Укажите автора материала.';
if ($university === '') $errors['university'] = 'Укажите университет/колледж.';
if ($direction === '') $errors['direction'] = 'Укажите направление или тему.';

if (!isset($_FILES['file']) || !is_array($_FILES['file'])) {
    $errors['file'] = 'Файл обязателен для загрузки.';
}

if ($errors !== []) {
    sendError('Ошибка валидации данных материала.', 422, $errors);
}

$file = $_FILES['file'];
if (($file['error'] ?? UPLOAD_ERR_NO_FILE) !== UPLOAD_ERR_OK) {
    sendError('Ошибка при передаче файла на сервер (код ' . (int)$file['error'] . ').', 400);
}

$maxBytes = (int)$config['upload']['max_size_bytes'];
$fileSize = (int)$file['size'];
if ($fileSize <= 0 || $fileSize > $maxBytes) {
    sendError('Размер файла должен быть от 1 байта до 20 МБ.', 413);
}

$originalName = basename((string)$file['name']);
$ext = mb_strtolower(pathinfo($originalName, PATHINFO_EXTENSION));
$allowedExt = $config['upload']['allowed_extensions'];
if (!in_array($ext, $allowedExt, true)) {
    sendError('Недопустимый формат файла. Разрешены: ' . implode(', ', $allowedExt), 422);
}

$finfo = new finfo(FILEINFO_MIME_TYPE);
$detectedMime = $finfo->file($file['tmp_name']) ?: 'application/octet-stream';
$allowedMimes = $config['upload']['allowed_mimes'][$ext] ?? [];
if (!in_array($detectedMime, $allowedMimes, true)) {
    sendError('Содержимое файла не соответствует расширению .' . $ext, 422);
}

$uploadDir = $config['upload']['dir'];
if (!is_dir($uploadDir) && !mkdir($uploadDir, 0755, true) && !is_dir($uploadDir)) {
    sendError('Не удалось подготовить директорию для сохранения файла.', 500);
}

$storedName = bin2hex(random_bytes(16)) . '.' . $ext;
$targetPath = $uploadDir . '/' . $storedName;

if (!move_uploaded_file($file['tmp_name'], $targetPath)) {
    sendError('Не удалось сохранить файл на сервере.', 500);
}

try {
    $stmt = $pdo->prepare(
        'INSERT INTO materials
         (title, description, material_author, uploader_id, university, direction,
          file_type, original_filename, stored_filename, file_size)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)'
    );
    $stmt->execute([
        $title,
        $description,
        $materialAuthor,
        $user['id'],
        $university,
        $direction,
        $ext,
        $originalName,
        $storedName,
        $fileSize,
    ]);
} catch (Throwable $e) {
    @unlink($targetPath);
    throw $e;
}

$newId = (int)$pdo->lastInsertId();
sendJson([
    'success' => true,
    'material' => [
        'id' => $newId,
        'title' => $title,
        'description' => $description,
        'material_author' => $materialAuthor,
        'uploader_id' => $user['id'],
        'uploader_name' => $user['full_name'],
        'university' => $university,
        'direction' => $direction,
        'file_type' => $ext,
        'original_filename' => $originalName,
        'file_size' => $fileSize,
        'avg_rating' => 0.0,
        'ratings_count' => 0,
        'my_rating' => null,
        'download_url' => '/api/materials.php?download_id=' . $newId,
    ],
], 201);