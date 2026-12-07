import test from 'node:test';
import assert from 'node:assert/strict';
import { findingsFor, verdict } from './security-audit.mjs';

const vulnerability = { VulnerabilityID:'CVE-synthetic',PkgName:'example',InstalledVersion:'1',Severity:'HIGH',FixedVersion:'2' };
test('FE build-only dependency is identified without accepting its risk automatically',()=>{
  const rows=findingsFor({Results:[{Vulnerabilities:[vulnerability]}]},
    {name:'frontend-dependencies',component:'FE',delivery:'lockfile'},'triage-owner',{'node_modules/example':{dev:true}});
  assert.equal(rows[0].presenceInDelivery,'build-only');assert.equal(rows[0].fixed,'2');
  assert.equal(rows[0].owner,'triage-owner');assert.equal(rows[0].decision,'BLOCK_PENDING_TRIAGE');
  assert.equal(verdict(rows,[]),'blocked');
});
test('OS finding belongs to DevOps and a scanner failure cannot produce a clean report',()=>{
  const rows=findingsFor({Results:[{Class:'os-pkgs',Vulnerabilities:[{...vulnerability,Severity:'CRITICAL'}]}]},
    {name:'backend-image',component:'BE',delivery:'runtime'},'triage-owner',{});
  assert.equal(rows[0].component,'DevOps');assert.equal(rows[0].presenceInDelivery,'runtime');
  assert.equal(verdict(rows,[{outcome:'tool_error'}]),'tool_error');
  assert.equal(verdict([],[{outcome:'tool_error'}]),'tool_error');
});
test('unknown FE delivery is not presented as absent from the shipped application',()=>{
  const rows=findingsFor({Results:[{Vulnerabilities:[{...vulnerability,Severity:'LOW',FixedVersion:undefined}]}]},
    {name:'frontend-dependencies',component:'FE',delivery:'lockfile'},'triage-owner',{});
  assert.equal(rows[0].presenceInDelivery,'unknown');assert.equal(rows[0].fixed,null);
  assert.equal(rows[0].decision,'REVIEW');assert.equal(verdict(rows,[]),'clear');
});
