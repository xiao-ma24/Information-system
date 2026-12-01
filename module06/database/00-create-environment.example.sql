CREATE DATABASE IF NOT EXISTS club_management
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'club_app'@'%'
    IDENTIFIED BY 'replace-with-database-password';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
    ON club_management.*
    TO 'club_app'@'%';

FLUSH PRIVILEGES;
