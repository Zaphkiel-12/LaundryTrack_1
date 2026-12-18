const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');
const config = require('../config');

const DIR = path.join(__dirname, '../../backups');
const XAMPP = 'C:/xampp/mysql/bin/mysqldump.exe';

function todayFile() {
  const d = new Date();
  const day = [d.getFullYear(), String(d.getMonth() + 1).padStart(2, '0'), String(d.getDate()).padStart(2, '0')].join('-');
  return path.join(DIR, `${config.db.database}_${day}.sql`);
}

/** Writes backups/laundrytrack_YYYY-MM-DD.sql with mysqldump. Old backups are never deleted. */
function backup() {
  fs.mkdirSync(DIR, { recursive: true });
  const exe = config.backup.mysqldump || (fs.existsSync(XAMPP) ? XAMPP : 'mysqldump');
  const target = todayFile();
  const temp = `${target}.part`;
  const { host, port, user, password, database } = config.db;
  return new Promise((resolve, reject) => {
    // The password goes through the environment so that it never shows on the command line.
    const env = password ? { ...process.env, MYSQL_PWD: password } : process.env;
    const args = ['-h', host, '-P', String(port), '-u', user, '--single-transaction', `--result-file=${temp}`, database];
    const p = spawn(exe, args, { env });
    let err = '';
    p.stderr.on('data', (d) => { err += d; });
    p.on('error', reject);
    p.on('close', (code) => {
      if (code !== 0) return reject(new Error(err.trim() || `mysqldump stopped with code ${code}`));
      fs.renameSync(temp, target);
      resolve(target);
    });
  });
}

/** SRS 7.4: one backup a day. Checks at start and then every hour while the API is running. */
function startBackupJob() {
  if (!config.backup.enabled) return;
  const run = async () => {
    if (fs.existsSync(todayFile())) return;
    try {
      console.log('Daily backup saved:', await backup());
    } catch (err) {
      console.error('Daily backup failed:', err.message);
    }
  };
  run();
  setInterval(run, 60 * 60 * 1000).unref();
}

module.exports = { backup, startBackupJob };
