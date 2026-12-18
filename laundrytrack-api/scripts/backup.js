// Makes today's backup now: npm run backup
require('../src/utils/backup').backup()
  .then((file) => console.log('Backup saved:', file))
  .catch((err) => { console.error('Backup failed:', err.message); process.exitCode = 1; });
