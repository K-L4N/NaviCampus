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

$sql_query = "SELECT entrance_id, block_name, entrance_label, latitude, longitude FROM block_entrances";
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

$entrance_rows = [];
while ($current_row = $query_result->fetch_assoc()) {
    $current_row['latitude'] = (float) $current_row['latitude'];
    $current_row['longitude'] = (float) $current_row['longitude'];
    $entrance_rows[] = $current_row;
}

echo json_encode([
    'status' => 'ok',
    'entrances' => $entrance_rows
]);

$query_result->free();
$db_connection->close();