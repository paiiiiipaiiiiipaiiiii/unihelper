<?php
declare(strict_types=1);

return [
    'db' => [
        'host' => getenv('DB_HOST') ?: '127.0.0.1',
        'port' => getenv('DB_PORT') ?: '3307',
        'name' => getenv('DB_NAME') ?: 'edu_platform',
        'user' => getenv('DB_USER') ?: 'root',
        'pass' => '',
        'charset' => 'utf8mb4',
    ],
    'upload' => [
        'dir' => __DIR__ . '/uploads',
        'max_size_bytes' => 20 * 1024 * 1024, // 20 MB
        'allowed_extensions' => ['pdf', 'docx', 'pptx', 'zip'],
        'allowed_mimes' => [
            'pdf'  => ['application/pdf'],
            'docx' => [
                'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
                'application/zip',
                'application/octet-stream',
            ],
            'pptx' => [
                'application/vnd.openxmlformats-officedocument.presentationml.presentation',
                'application/zip',
                'application/octet-stream',
            ],
            'zip'  => [
                'application/zip',
                'application/x-zip-compressed',
                'application/octet-stream',
            ],
        ],
    ],
    'token_ttl_days' => 30,
];