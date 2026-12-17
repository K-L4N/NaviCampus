<?php
header('Content-Type: application/json; charset=utf-8');

$db_host = getenv('DB_HOST') ?: '127.0.0.1';
$db_name = getenv('DB_NAME') ?: 'navicampus_db';
$db_user = getenv('DB_USER') ?: 'root';
$db_pass = getenv('DB_PASS') ?: '';

$db_connection = new mysqli($db_host, $db_user, $db_pass, $db_name);

if ($db_connection->connect_error) {
    http_response_code(500);
    echo json_encode([
        'status' => 'error',
        'message' => 'Database connection failed: ' . $db_connection->connect_error
    ]);
    exit;
}

$db_connection->set_charset('utf8mb4');

$sql_query = "SELECT id, room_code, room_name, block_name, floor FROM rooms ORDER BY block_name, floor, room_name";
$query_result = $db_connection->query($sql_query);

if (!$query_result) {
    http_response_code(500);
    echo json_encode([
        'status' => 'error',
        'message' => 'Query failed: ' . $db_connection->error
    ]);
    $db_connection->close();
    exit;
}

$room_rows = [];
while ($current_row = $query_result->fetch_assoc()) {
    $current_row['id'] = (int) $current_row['id'];
    $current_row['floor'] = (int) $current_row['floor'];
    $room_rows[] = $current_row;
}

echo json_encode([
    'status' => 'ok',
    'rooms' => $room_rows
]);

$query_result->free();
$db_connection->close();