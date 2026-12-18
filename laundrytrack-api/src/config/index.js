require('dotenv').config({ path: require('path').join(__dirname, '../../.env'), quiet: true });

for (const k of ['DB_HOST', 'DB_USER', 'DB_NAME', 'JWT_SECRET']) {
  if (!process.env[k]) {
    console.error(`Missing required environment variable: ${k} (see .env.example)`);
    process.exit(1);
  }
}

module.exports = {
  port: Number(process.env.PORT) || 3000,
  db: {
    host: process.env.DB_HOST,
    port: Number(process.env.DB_PORT) || 3306,
    user: process.env.DB_USER,
    password: process.env.DB_PASSWORD || '',
    database: process.env.DB_NAME,
  },
  jwtSecret: process.env.JWT_SECRET,
  jwtExpiresIn: '8h',                                              // NFR-04
  bcryptCost: Math.max(10, Number(process.env.BCRYPT_COST) || 10), // NFR-03
  sms: {
    enabled: process.env.SMS_ENABLED === 'true',
    apiKey: process.env.SEMAPHORE_API_KEY || '',
    sender: process.env.SEMAPHORE_SENDER_NAME || '',
    url: process.env.SMS_API_URL || 'https://api.semaphore.co/api/v4/messages',
    timeoutMs: 10000,   // NFR-02
    maxRetries: 3,      // NFR-09
    retryAfterMin: 5,   // NFR-09
  },
  backup: {
    enabled: process.env.BACKUP_ENABLED !== 'false', // SRS 7.4: daily backup
    mysqldump: process.env.MYSQLDUMP_PATH || '',
  },
};
