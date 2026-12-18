const config = require('./config');
const app = require('./app');
const { startRetryJob } = require('./utils/sms');
const { startBackupJob } = require('./utils/backup');

app.listen(config.port, (err) => {
  if (err) {
    console.error(err.code === 'EADDRINUSE'
      ? `Port ${config.port} is already in use. Is the API already running?`
      : err.message);
    process.exit(1);
  }
  console.log(`LaundryTrack API listening on http://localhost:${config.port}/api/v1`);
  console.log(`API documentation: http://localhost:${config.port}/docs`);
  startRetryJob();
  startBackupJob();
});
