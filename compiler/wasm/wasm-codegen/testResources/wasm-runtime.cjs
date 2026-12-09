const assert = require('node:assert/strict');
const fs = require('node:fs');
const { WASI } = require('node:wasi');

function load(path) {
    const bytes = fs.readFileSync(path);
    assert.ok(WebAssembly.validate(bytes), path);
    return new WebAssembly.Module(bytes);
}

const core = new WebAssembly.Instance(load(process.argv[2]));
assert.equal(core.exports.main(), 42);
assert.equal(core.exports.choose(1), 7);
assert.equal(core.exports.choose(0), -3);
assert.ok(core.exports.memory instanceof WebAssembly.Memory);
assert.equal(core.exports._start, undefined);

const wasi = new WASI({ version: 'preview1', returnOnExit: true });
const command = new WebAssembly.Instance(load(process.argv[3]), { wasi_snapshot_preview1: wasi.wasiImport });
assert.equal(wasi.start(command), 42);
assert.equal(command.exports.main, undefined);
console.log(`Node.js ${process.version}: Core exports and WASI Preview 1 exit code verified`);
