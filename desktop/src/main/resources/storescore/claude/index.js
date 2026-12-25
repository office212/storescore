// Runs in Claude's own Node. It only starts the StoreScore that is installed on this computer and passes on what the two say to each other.
const { spawn } = require('child_process'), { existsSync } = require('fs'), { join } = require('path'), { homedir } = require('os');
const at = p => p && existsSync(p), local = process.env.LOCALAPPDATA, files = process.env.ProgramFiles;
const program = [PROGRAM, local && join(local, 'StoreScore', 'StoreScore.exe'), files && join(files, 'StoreScore', 'StoreScore.exe'), '/Applications/StoreScore.app/Contents/MacOS/StoreScore',
  join(homedir(), 'Applications/StoreScore.app/Contents/MacOS/StoreScore'), '/opt/storescore/bin/StoreScore'].find(at);
if (!program) { console.error('StoreScore 1.3 or newer is not installed on this computer: https://office212.github.io/storescore/#get'); process.exit(1); }
const p = spawn(program, ['--mcp'], { stdio: ['pipe', 'pipe', 'inherit'], windowsHide: true });
p.on('error', e => { console.error(String(e)); process.exit(1); }); p.on('exit', c => process.exit(c ?? 1)); p.stdin.on('error', () => { });
process.stdin.pipe(p.stdin); p.stdout.pipe(process.stdout);
