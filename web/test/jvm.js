// The engine's command line on the JVM, for comparison. See engine/src/main/kotlin/com/storescore/engine/tools/Cli.kt.
const { execFileSync } = require('child_process'), root = require('path').join(__dirname, '../..');
module.exports = (...args) => execFileSync('./gradlew', ['-q', '--console=plain', ':engine:cli', '--args=' + args.map(a => `'${a}'`).join(' ')], { cwd: root, stdio: ['ignore', 'pipe', 'pipe'], maxBuffer: 1 << 28 }).toString();
