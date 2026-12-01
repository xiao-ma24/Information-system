# Source this example after filling the separate, private deployment environment.
export SPRING_PROFILES_ACTIVE=class
export PORT=18080
export SERVER_ADDRESS=127.0.0.1
export DB_URL='jdbc:mysql://faculty-rds.example.invalid:3306/faculty_mgmt?allowPublicKeyRetrieval=true&connectionTimeZone=%2B08:00&forceConnectionTimeZoneToSession=true&sslMode=DISABLED'
# Supply DB_USER, DB_PASSWORD, FACULTY_IDENTITY_KEY, FACULTY_LOOKUP_KEY,
# and FACULTY_STORAGE through the private deployment environment.
export FACULTY_MIGRATE=false
export FACULTY_SEED_ENABLED=false
export FACULTY_JOBS_ENABLED=false
export FACULTY_DB_POOL_SIZE=3
export FACULTY_DB_MIN_IDLE=1
# Set FACULTY_SECURE_COOKIE=true for HTTPS.
