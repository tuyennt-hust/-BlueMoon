const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const path = require('node:path');
const acceptance = process.argv.includes('--acceptance');
const schema = acceptance ? 'bluemoonshowcaseacceptance' : 'bluemoon_showcase';
const port = acceptance || !process.argv.includes('--runtime') ? 9066 : 9090;
const stateDir = path.resolve(__dirname, '../../target/final-06', acceptance ? 'replay' : '.');
const origin = `http://127.0.0.1:${port}/api`;

async function main() {
  assert.equal(process.env.BM_SHOWCASE_ACK, schema);
  const owner = spawnSync('powershell.exe', ['-NoProfile','-Command',
    `$p=Get-NetTCPConnection -LocalPort ${port} -State Listen | Select-Object -First 1; if(!$p){exit 1}; $j=Get-CimInstance Win32_Process -Filter ('ProcessId='+$p.OwningProcess); $arguments=$j.CommandLine.Replace([string][char]34,'').Split([char]32); if($p.LocalAddress -ne '127.0.0.1' -or $j.Name -ne 'java.exe' -or '--server.port=${port}' -notin $arguments -or '--spring.datasource.url=jdbc:mysql://127.0.0.1:3306/${schema}' -notin $arguments){exit 1}`],
    { encoding: 'utf8' });
  assert.equal(owner.status, 0, 'Showcase listener guard failed');
  const credential = spawnSync('powershell.exe', ['-NoProfile','-Command',
    '(New-Object Net.NetworkCredential("", (Get-Content -LiteralPath $env:BM_DPAPI -Raw | ConvertTo-SecureString))).Password'],
    { encoding: 'utf8', env: { ...process.env, BM_DPAPI: path.join(stateDir, 'showcase-admin.dpapi') } });
  assert.equal(credential.status, 0);
  const login = await fetch(origin + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ name: 'showcase_admin', password: credential.stdout.trim() }) });
  assert.equal(login.status, 200);
  const { token } = await login.json();
  async function call(endpoint, body) {
    const response = await fetch(origin + endpoint, {
      headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' },
      ...(body === undefined ? {} : { method: 'POST', body: JSON.stringify(body) }),
    });
    assert.ok(response.ok, `${endpoint}: HTTP ${response.status}`);
    return response.json();
  }
  const [parking, community] = [
    ['SC-CAR', 'Gửi ô tô theo tháng', 'xe/tháng', 1200000],
    ['SC-COMMUNITY', 'Sinh hoạt cộng đồng', 'hộ', 100000],
  ];
  const types = await call('/admin/fee-types');
  for (const [feeCode, name, unit, defaultAmount] of [parking, community]) {
    if (!types.some(row => row.feeCode === feeCode)) await call('/admin/fee-types', { feeCode, name, unit, defaultAmount, mandatory: false });
  }
  const campaigns = await call('/admin/fee-campaigns');
  const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh', dateStyle: 'short' }).format(new Date());
  for (let i = 1; i <= 6; i++) {
    const [feeCode, name, , defaultAmount] = i <= 3 ? parking : community;
    const campaignCode = 'SC-DEMO-' + i;
    let campaign = campaigns.find(row => row.campaignCode === campaignCode);
    if (!campaign) {
      const result = await call('/admin/fee-campaigns', { campaignCode, feeCode, name: name + ' — đợt ' + i,
        period: today.slice(0, 7), dueDate: today, mandatory: false, defaultAmount });
      campaign = result.campaign ?? (await call('/admin/fee-campaigns')).find(row => row.campaignCode === campaignCode);
    }
    assert.ok(campaign?.id && campaign.feeCode === feeCode);
    if (i % 2 === 0 && campaign.status === 'OPEN') {
      await call('/admin/fee-campaigns/' + campaign.id + '/close', {});
    } else {
      assert.equal(campaign.status, i % 2 === 0 ? 'CLOSED' : 'OPEN');
    }
  }
  const result = (await call('/admin/fee-campaigns')).filter(row => row.campaignCode.startsWith('SC-DEMO-'));
  assert.equal(result.filter(row => row.status === 'OPEN').length, 3);
  assert.equal(result.filter(row => row.status === 'CLOSED').length, 3);
  console.log('Six showcase fee campaigns: three OPEN, three CLOSED; car parking catalog 1200000 VND/month.');
}
main().catch(error => { console.error(error.message); process.exitCode = 1; });
