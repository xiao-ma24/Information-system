# Copy values into the deployment environment; this file contains no credentials.
$env:SPRING_PROFILES_ACTIVE = 'class'
$env:PORT = '18080'
$env:SERVER_ADDRESS = '127.0.0.1'
$env:DB_URL = 'jdbc:mysql://faculty-rds.example.invalid:3306/faculty_mgmt?allowPublicKeyRetrieval=true&connectionTimeZone=%2B08:00&forceConnectionTimeZoneToSession=true&sslMode=DISABLED'
# Set DB_USER and DB_PASSWORD using the account assigned by the DBA.
# Set FACULTY_IDENTITY_KEY and FACULTY_LOOKUP_KEY using the keys associated
# with the data being migrated. Each must encode 32 bytes as Base64.
# Set FACULTY_STORAGE to the persistent attachments directory.
$env:FACULTY_MIGRATE = 'false'
$env:FACULTY_SEED_ENABLED = 'false'
$env:FACULTY_JOBS_ENABLED = 'false'
$env:FACULTY_DB_POOL_SIZE = '3'
$env:FACULTY_DB_MIN_IDLE = '1'
# Set FACULTY_SECURE_COOKIE=true when the browser uses HTTPS.
