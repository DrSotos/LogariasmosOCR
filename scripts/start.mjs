// Windows launcher. Only the backend process receives the selected credential.
import { spawn, spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { once } from 'node:events';
import { existsSync, readFileSync, renameSync, writeFileSync } from 'node:fs';
import { connect, createServer } from 'node:net';
import { setTimeout as wait } from 'node:timers/promises';
import * as util from 'node:util';

const url = 'http://localhost:4200';
// A second Start contacts only the launcher for this checkout, never an arbitrary port owner.
const project = createHash('sha256').update(process.cwd().toLowerCase()).digest('hex');
const pipe = '\\\\.\\pipe\\LogariasmosOCR-' + project;
const children = new Set();
const inherited = {};
for (const name of ['AI_PROVIDER', 'AI_API_KEY', 'GEMINI_API_KEY', 'OPENAI_API_KEY', 'ANTHROPIC_API_KEY',
                    'GEMINI_USE_WINDOWS_KEY', 'AI_USE_WINDOWS_KEY']) {
  inherited[name] = process.env[name];
  delete process.env[name];
}
const cmd = process.env.ComSpec;
const shell = command => [cmd, ['/d', '/c', command]];

function checkTools() {
  if (Number(process.versions.node.split('.')[0]) < 24) throw Error('Use Node.js 24. See README.md.');
  for (const [command, version] of [
    ['javac -version', /javac 21\b/],
    ['mvn.cmd -v', /Apache Maven 3\./],
    ['npm.cmd -v', /\d+\.\d+\.\d+/]
  ]) {
    const result = spawnSync(...shell(command), { encoding: 'utf8' });
    if (result.status !== 0 || !version.test(result.stdout)) {
      throw Error('Check ' + command + ' and the Windows prerequisites in README.md.');
    }
  }
}

function backendSettings() {
  // Parse data only. Never execute .env as a shell script or forward unrelated variables.
  const config = existsSync('.env') ? util.parseEnv(readFileSync('.env', 'utf8')) : inherited;
  const provider = (config.AI_PROVIDER ?? 'gemini').trim().toLowerCase();
  if (!['gemini', 'openai', 'anthropic'].includes(provider)) {
    throw Error('Check AI_PROVIDER. Choose gemini, openai or anthropic.');
  }
  const settings = { AI_PROVIDER: provider };
  const key = (config.AI_API_KEY ?? config[provider.toUpperCase() + '_API_KEY'] ?? '').trim();
  if (key && key !== 'replace_with_your_api_key') {
    if (!/^[\w.-]{20,}$/.test(key)) throw Error('Check the API key format in .env.');
    settings.AI_API_KEY = key;
  } else if (config.AI_USE_WINDOWS_KEY === 'true'
      || (provider === 'gemini' && config.GEMINI_USE_WINDOWS_KEY === 'true')) {
    const file = process.env.LOCALAPPDATA + '/LogariasmosTools/' + provider + '.xml';
    if (!existsSync(file)) throw Error('Check the encrypted key for ' + provider + '. See README.md.');
    settings.AI_USE_WINDOWS_KEY = 'true';
  }
  return settings;
}

function listening(port, host) {
  return new Promise(resolve => {
    const socket = connect({ port, host });
    socket.once('connect', () => { socket.destroy(); resolve(true); });
    socket.once('error', () => resolve(false));
  });
}

async function ready(settings) {
  try {
    const page = await fetch(url, { signal: AbortSignal.timeout(2500) });
    if (!page.ok || !(await page.text()).includes('Logariasmos OCR')) return false;
    const response = await fetch(url + '/api/extract', { signal: AbortSignal.timeout(2500) });
    if (!response.ok) return false;
    const info = await response.json();
    const labels = { gemini: 'Google Gemini', openai: 'OpenAI', anthropic: 'Anthropic Claude' };
    if (info.provider !== labels[settings.AI_PROVIDER]) return false;
    if (!info.configured && (settings.AI_API_KEY || settings.AI_USE_WINDOWS_KEY)) {
      console.error('The key does not match the selected provider. Check .env.');
    }
    console.log(info.provider + (info.configured ? ' - key loaded.' : ' - manual entry only.'));
    return true;
  } catch { return false; }
}

// Compare the configuration in the owning process. Only a status word crosses the pipe.
async function listenForRestart(settings) {
  let starting = true;
  const server = createServer(socket => {
    socket.on('error', () => {});
    socket.setTimeout(5000, () => socket.destroy());
    socket.once('data', message => {
      if (message.toString() !== 'start') return socket.destroy();
      if (starting) return socket.end('starting');
      try {
        // An inherited or encrypted key may have changed outside this process.
        if (existsSync('.env') && !settings.AI_USE_WINDOWS_KEY
            && util.isDeepStrictEqual(settings, backendSettings())) {
          return socket.end('reuse');
        }
        socket.end('restart', () => stop(0));
      } catch { socket.end('invalid'); }
    });
  }).on('error', () => {
    console.error('Another launcher is active for this folder.');
    stop(1);
  }).listen(pipe);
  await once(server, 'listening');
  return () => { starting = false; };
}

function previousInstance() {
  return new Promise(resolve => {
    const socket = connect(pipe);
    socket.once('connect', () => socket.write('start'));
    let reply = '';
    socket.setTimeout(5000, () => socket.destroy());
    socket.on('data', data => { reply += data; });
    socket.on('error', () => {});
    socket.on('close', () => resolve(reply));
  });
}

function run(name, cwd, [program, args], settings = {}) {
  const child = spawn(program, args, {
    cwd, stdio: 'ignore', env: { ...process.env, ...settings }
  });
  children.add(child);
  return new Promise(resolve => {
    child.once('error', () => resolve(name));
    child.once('close', code => {
      children.delete(child);
      resolve(code === 0 ? null : name);
    });
  });
}

function checkWildFly() {
  // Maven reuses an existing server directory even if provisioning was interrupted.
  const home = 'backend/target/server';
  if (!existsSync(home)) return;
  const required = ['jboss-modules.jar', 'modules/system/layers/base', 'standalone/configuration/standalone.xml'];
  if (required.every(file => existsSync(home + '/' + file))) return;
  try {
    renameSync(home, home + '-incomplete-' + Date.now());
  } catch {
    throw Error('Check that no other WildFly setup is running, then run start.cmd again.');
  }
  console.log('Incomplete WildFly installation found. Reinstalling it now. Keep this window open.');
}

async function installFrontend() {
  const stamp = 'frontend/node_modules/.logariasmos-lock';
  const hash = createHash('sha256');
  for (const file of ['package.json', 'package-lock.json']) hash.update(readFileSync('frontend/' + file));
  const fingerprint = hash.digest('hex');
  if (existsSync('frontend/node_modules/.bin/ng.cmd') && existsSync(stamp)
      && readFileSync(stamp, 'utf8') === fingerprint) return;
  console.log('Installing locked Angular dependencies...');
  if (await run('npm', 'frontend', shell('npm.cmd ci --no-fund --no-audit'))) {
    throw Error('Dependency installation failed. Run npm.cmd ci in frontend for details.');
  }
  writeFileSync(stamp, fingerprint);
}

function stop(code) {
  // Only stop process trees launched by this instance, never an existing listener.
  for (const child of children) {
    if (child.pid && child.exitCode === null) {
      spawnSync('taskkill.exe', ['/PID', String(child.pid), '/T', '/F'], { stdio: 'ignore' });
    }
  }
  process.exit(code);
}

function openPage() {
  console.log('Ready at ' + url);
  spawn('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', "Start-Process '" + url + "'"],
    { stdio: 'ignore', windowsHide: true }).on('error', () => console.log('Open the link above.'));
}

async function main() {
  checkTools();
  const settings = backendSettings();
  const previous = await previousInstance();
  if (previous === 'starting') {
    console.log('Setup is already running. Wait for Ready in the first window.');
    return;
  }
  if (previous === 'invalid') throw Error('Check the configuration in .env.');
  if (previous === 'reuse' && await ready(settings)) {
    return openPage();
  }
  if (previous === 'restart') {
    console.log('Reloading configuration. Restarting this application...');
    for (let i = 0; i < 30; i++) {
      await wait(500);
      if (!await listening(4200, 'localhost') && !await listening(8080, '127.0.0.1')
          && !await listening(9990, '127.0.0.1')) break;
    }
  }
  for (const port of [4200, 8080, 9990]) {
    if (await listening(port, port === 4200 ? 'localhost' : '127.0.0.1')) {
      throw Error('Port ' + port + ' is busy. Close the other service and try again.');
    }
  }
  // Acquire the checkout pipe before another Start can move an in-progress installation.
  const markReady = await listenForRestart(settings);
  await installFrontend();
  checkWildFly();
  console.log('Starting Angular and WildFly. The first run may take several minutes.');
  console.log('Keep this window open. Press Ctrl+C here to stop both services.');
  const frontend = run('Angular', 'frontend', shell('npm.cmd start'));
  const backend = run('WildFly', 'backend', ['powershell.exe', [
    '-NoProfile', '-NonInteractive', '-Command', `
      $ErrorActionPreference = 'Stop'
      if ($env:AI_USE_WINDOWS_KEY -eq 'true') {
        $secret = Import-Clixml -LiteralPath "$env:LOCALAPPDATA\\LogariasmosTools\\$($env:AI_PROVIDER).xml"
        $env:AI_API_KEY = [Net.NetworkCredential]::new('', $secret).Password
      }
      mvn.cmd -B wildfly:run
      exit $LASTEXITCODE
    `
  ]], settings);
  Promise.race([frontend, backend]).then(name => {
    console.error((name || 'A service') + ' stopped. See Troubleshooting in README.md.');
    stop(1);
  });
  const deadline = Date.now() + 15 * 60_000;
  while (Date.now() < deadline) {
    if (await ready(settings)) {
      markReady();
      return openPage();
    }
    await wait(2000);
  }
  throw Error('Startup timed out. See Troubleshooting in README.md.');
}

process.on('SIGINT', () => stop(0));
process.on('SIGBREAK', () => stop(0));
main().catch(error => {
  console.error(error.message.startsWith('Check ') || error.message.includes('README.md')
    || error.message.startsWith('Port ') ? error.message : 'Startup failed. See README.md.');
  stop(1);
});
