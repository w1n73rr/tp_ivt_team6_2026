import { spawnSync } from 'node:child_process';
import { readFileSync, writeFileSync, mkdirSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { pathToFileURL } from 'node:url';

export function verdict(findings, errors) {
  return errors.length ? 'tool_error' : findings.some(f => ['HIGH','CRITICAL'].includes(f.severity)) ? 'blocked' : 'clear';
}
export function scanArguments(target, output) {
  // fs is the pre-build scanner; rootfs and image analyze built JARs/binaries.
  // Only fs accepts --include-dev-deps in the pinned Trivy version.
  return [target.mode, '--scanners', 'vuln', ...(target.mode === 'fs' ? ['--include-dev-deps'] : []),
    '--list-all-pkgs', '--format', 'json', '--exit-code', '0', '--timeout', '10m', '--quiet',
    '--output', output, target.value];
}
export function findingsFor(report, target, owner, lock) {
  return report.Results.flatMap(group => (group.Vulnerabilities ?? []).map(finding => {
    const packageInfo = lock[`node_modules/${finding.PkgName}`];
    const delivery = target.delivery === 'lockfile'
      ? (packageInfo ? (packageInfo.dev ? 'build-only' : 'runtime-dependency') : 'unknown') : target.delivery;
    return { target: target.name, component: group.Class === 'os-pkgs' ? 'DevOps' : target.component,
      id: finding.VulnerabilityID, package: finding.PkgName, installed: finding.InstalledVersion,
      fixed: finding.FixedVersion ?? null, severity: finding.Severity, presenceInDelivery: delivery,
      owner, decision: ['HIGH','CRITICAL'].includes(finding.Severity) ? 'BLOCK_PENDING_TRIAGE' : 'REVIEW',
      source: finding.PrimaryURL ?? null };
  }));
}

export function audit() {
// Operates on the exact build artifacts/images of this CI run. Never scans secrets or executes application code.
const directory = 'security-reports';
mkdirSync(directory, { recursive: true });
const summary = { sha: process.env.GITHUB_SHA ?? 'local', createdAt: new Date().toISOString(),
  scanner: 'Trivy 0.77.0', gate: 'not_run', targets: [], findings: [], errors: [] };
const run = (command, args) => spawnSync(command, args, { encoding: 'utf8', timeout: 660_000, maxBuffer: 64 * 1024 * 1024 });
const save = (name, value) => writeFileSync(`${directory}/${name}`, JSON.stringify(value, null, 2));
const owner = process.env.SECURITY_TRIAGE_OWNER ?? 'issue-174-assignee';
let lock = {};
try { lock = JSON.parse(readFileSync('frontend/package-lock.json', 'utf8')).packages ?? {}; }
catch { summary.errors.push({ target: 'FE lockfile', outcome: 'tool_error', reason: 'LOCKFILE_UNREADABLE' }); }

const targets = [
  { name: 'frontend-dependencies', mode: 'fs', value: 'frontend', component: 'FE', delivery: 'lockfile' },
  { name: 'backend-jar', mode: 'rootfs', value: 'deploy/package/backend', component: 'BE', delivery: 'runtime' },
];
try {
  const config = run('docker', ['compose', 'config', '--format', 'json']);
  if (config.status !== 0) throw new Error();
  const services = JSON.parse(config.stdout).services;
  for (const [name, value, component] of [
    ['backend-image', process.env.CI_BACKEND_IMAGE, 'BE'],
    ['frontend-image', process.env.CI_FRONTEND_IMAGE, 'FE'],
    ['postgres-image', services['exam-ai-db'].image, 'DevOps'],
    ['seaweedfs-image', services.seaweedfs.image, 'DevOps'],
  ]) {
    if (typeof value !== 'string' || !/^[a-z0-9][a-z0-9/._:@-]+$/i.test(value)) throw new Error();
    targets.push({ name, mode: 'image', value, component, delivery: 'runtime' });
  }
} catch { summary.errors.push({ target: 'images', outcome: 'tool_error', reason: 'IMAGE_CONFIG_UNAVAILABLE' }); }

try {
  if (!existsSync('deploy/package/backend/app.jar')) throw new Error();
  summary.jarSha256 = createHash('sha256').update(readFileSync('deploy/package/backend/app.jar')).digest('hex');
  const version = run('trivy', ['version', '--format', 'json']);
  if (version.status !== 0) throw new Error();
  save('scanner-version.json', JSON.parse(version.stdout));
} catch { summary.errors.push({ target: 'scanner', outcome: 'tool_error', reason: 'ARTIFACT_OR_SCANNER_UNAVAILABLE' }); }

for (const target of targets) {
  try {
    const metadata = { ...target };
    if (target.mode === 'image') {
      let inspect = run('docker', ['image', 'inspect', target.value]);
      if (inspect.status !== 0) {
        if (run('docker', ['pull', target.value]).status !== 0) throw new Error('IMAGE_UNAVAILABLE');
        inspect = run('docker', ['image', 'inspect', target.value]);
      }
      if (inspect.status !== 0) throw new Error('IMAGE_UNAVAILABLE');
      const image = JSON.parse(inspect.stdout)[0];
      metadata.imageId = image.Id; metadata.repoDigests = image.RepoDigests ?? [];
    }
    const output = `${directory}/${target.name}.json`;
    const result = run('trivy', scanArguments(target, output));
    if (result.status !== 0 || !existsSync(output)) {
      // Record execution diagnostics without dumping tool output or image environments.
      summary.errors.push({ target: target.name, outcome: 'tool_error', reason: 'SCANNER_FAILED',
        exitStatus: result.status, signal: result.signal, systemCode: result.error?.code ?? null });
      continue;
    }
    const report = JSON.parse(readFileSync(output, 'utf8'));
    if (!Array.isArray(report.Results) || report.Results.length === 0) throw new Error('NO_INVENTORY');
    // Image environment/history are not required for vulnerability evidence and may contain unrelated data.
    if (report.Metadata) delete report.Metadata.ImageConfig;
    save(`${target.name}.json`, report);
    metadata.outcome = 'scanned';summary.targets.push(metadata);
    summary.findings.push(...findingsFor(report, target, owner, lock));
  } catch (error) {
    summary.errors.push({ target: target.name, outcome: 'tool_error', reason:
      ['IMAGE_UNAVAILABLE','SCANNER_FAILED','NO_INVENTORY'].includes(error.message) ? error.message : 'REPORT_UNREADABLE' });
  }
}
// Databases are downloaded lazily during scanning. Capture their versions after
// every target, so the report describes the DBs actually used by this run.
try {
  const version = run('trivy', ['version', '--format', 'json']);
  if (version.status !== 0) throw new Error();
  save('scanner-version.json', JSON.parse(version.stdout));
} catch {
  summary.errors.push({ target: 'scanner', outcome: 'tool_error', reason: 'FINAL_SCANNER_VERSION_UNAVAILABLE' });
}
summary.blockers = summary.findings.filter(f => ['HIGH', 'CRITICAL'].includes(f.severity)).length;
summary.gate = verdict(summary.findings, summary.errors);
save('summary.json', summary);
console.log(`Security ${summary.sha}: ${summary.gate}; HIGH/CRITICAL=${summary.blockers}; tool_errors=${summary.errors.length}`);
// Failure of a scanner must never be confused with a clean scan. No automatic risk exceptions.
process.exitCode = summary.errors.length ? 2 : summary.blockers ? 1 : 0;

}
if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) audit();
