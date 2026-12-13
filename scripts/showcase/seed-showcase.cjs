const assert = require('node:assert/strict');
const { randomBytes } = require('node:crypto');
const { spawnSync } = require('node:child_process');
const path = require('node:path');
const acceptance = process.argv.includes('--acceptance');
const schema = acceptance ? 'bluemoonshowcaseacceptance' : 'bluemoon_showcase';
const port = acceptance || !process.argv.includes('--runtime') ? 9066 : 9090;
const stateDir = path.resolve(__dirname, '../../target/final-06', acceptance ? 'replay' : '.');
const fs = require('node:fs');

// Dedicated initialization instance. Its JDBC schema and grants are verified below.
const origin = `http://127.0.0.1:${port}`;
const adminFile = path.join(stateDir, 'showcase-admin.dpapi');
const residentFile = path.join(stateDir, 'showcase-residents.dpapi');
function passwordFrom(file) {
  const read = spawnSync('powershell.exe', ['-NoProfile','-Command',
    '(New-Object Net.NetworkCredential("", (Get-Content -LiteralPath $env:BM_DPAPI -Raw | ConvertTo-SecureString))).Password'],
  { encoding: 'utf8', env: { ...process.env, BM_DPAPI: file } });
  assert.equal(read.status, 0, 'DPAPI read failed');
  return read.stdout.trim();
}
async function main() {
  assert.equal(process.env.BM_SHOWCASE_ACK, schema);
  const bind = spawnSync('powershell.exe', ['-NoProfile','-Command',
    `$p=Get-NetTCPConnection -LocalPort ${port} -State Listen | Select-Object -First 1; if(!$p){exit 1}; $j=Get-CimInstance Win32_Process -Filter ('ProcessId='+$p.OwningProcess); $arguments=$j.CommandLine.Replace([string][char]34,'').Split([char]32); if($p.LocalAddress -ne '127.0.0.1' -or $j.Name -ne 'java.exe' -or '--server.port=${port}' -notin $arguments -or '--spring.datasource.url=jdbc:mysql://127.0.0.1:3306/${schema}' -notin $arguments){exit 1}`],
  { encoding: 'utf8' });
  assert.equal(bind.status, 0, 'Showcase bootstrap process identity check failed');
  const login = await fetch(origin + '/api/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ name: 'showcase_admin', password: passwordFrom(adminFile) }) });
  assert.equal(login.status, 200);
  const { token } = await login.json();
  assert.ok(token);
  async function call(endpoint, body) {
    const response = await fetch(origin + '/api' + endpoint, {
      headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' },
      ...(body === undefined ? {} : { method: 'POST', body: JSON.stringify(body) }),
    });
    assert.ok(response.ok, `${endpoint}: HTTP ${response.status}`);
    const raw = await response.text();
    try { return JSON.parse(raw); } catch { return raw; }
  }
  const previousBills = await call('/admin/bills');
  if (previousBills.length) {
    assert.equal(previousBills.length, 96, 'Partial or unrelated dataset: inspect without overwriting');
    assert.ok(fs.existsSync(residentFile) && previousBills.every(bill => bill.description.startsWith('Showcase ')));
    for (const [status, count, amount] of [['UNPAID',64,12800000], ['PAID',16,2800000], ['CANCELLED',16,3600000]]) {
      const selected = previousBills.filter(bill => bill.status === status);
      assert.equal(selected.length, count, 'Unexpected invoice status count');
      assert.equal(selected.reduce((sum, bill) => sum + Number(bill.amount), 0), amount, 'Unexpected invoice total');
    }
    const stats = await call('/admin/payments/statistics?allTime=true');
    assert.equal(stats.cashFlowTransactionPeriod.collected, 2800000, 'Unexpected payment total');
    console.log('Showcase already seeded; no data changed.');
    return;
  }
  const apartments = (await call('/apartments/list')).filter(a => a.type === 'STANDARD' && a.status === 'VACANT')
    .sort((a,b) => a.apartmentNumber.localeCompare(b.apartmentNumber)).slice(0, 20);
  assert.equal(apartments.length, 20, 'Expected at least 20 vacant initializer apartments');
  assert.equal((await call('/admin/bills')).length, 0, 'Stop on existing bills');
  assert.ok(!fs.existsSync(residentFile), 'Preserve existing resident credentials');
  const credentials = Array.from({ length: 6 }, (_, i) => ({
    name: `showcase_resident_${i + 1}`, password: 'Show!' + randomBytes(4).toString('hex'),
  }));
  const saved = spawnSync('powershell.exe', ['-NoProfile','-Command',
    'ConvertFrom-SecureString (ConvertTo-SecureString ([Console]::ReadLine()) -AsPlainText -Force) | Set-Content -LiteralPath $env:BM_DPAPI -Encoding ASCII -NoNewline'],
  { encoding: 'utf8', input: JSON.stringify(credentials) + '\n', env: { ...process.env, BM_DPAPI: residentFile } });
  assert.equal(saved.status, 0, 'DPAPI save failed');
  const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh', dateStyle: 'short' }).format(new Date());
  const due = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh', dateStyle: 'short' }).format(new Date(Date.now() + 15 * 86400000));
  const given = ['Minh Anh','Thảo Linh','Quang Huy','Bảo Ngọc','Gia Bảo','Thanh Hà','Hoàng Nam','Hải Yến'];
  const families = ['Nguyễn','Trần','Lê','Phạm','Vũ','Đỗ'];
  for (let i = 0; i < 48; i++) {
    const name = credentials[i]?.name ?? `showcase_resident_${i + 1}`;
    await call('/admin/users/add', { name, password: credentials[i]?.password ?? 'Show!' + randomBytes(4).toString('hex'),
      email: name + '@example.test', role: 'USER', status: 'THUONGTRU', fullName: families[Math.floor(i / 8)] + ' ' + given[i % 8],
      apartmentNumbers: [], age: 23 + i % 40, phone: '09000' + String(i + 1).padStart(5, '0') });
  }
  const users = await call('/admin/users');
  const residents = new Map();
  for (const account of users.filter(row => row.name.startsWith('showcase_resident_'))) {
    residents.set(account.name, await call('/admin/users/resident-info/' + account.id));
  }
  for (let i = 0; i < 16; i++) {
    const apartment = apartments[i];
    const resident = number => residents.get('showcase_resident_' + number);
    const household = await call('/admin/households', { apartmentId: apartment.id,
      headResidentId: resident(i + 1).id, startDate: today, residenceType: 'THUONGTRU',
      occupancyType: i % 2 ? 'RENTAL' : 'OWNER_OCCUPIED' });
    for (const offset of [17, 33]) await call(`/admin/households/${household.id}/members`, {
      residentId: resident(i + offset).id, startDate: today, residenceType: 'THUONGTRU',
    });
    for (let j = 0; j < 6; j++) {
      await call('/admin/bills', { apartmentNumber: apartment.apartmentNumber, householdId: household.id,
        billType: 'OTHER', description: `Showcase ${apartment.apartmentNumber} - ${j + 1}`, amount: 100000 + (i + j) * 10000, dueDate: due });
    }
  }
  const bills = await call('/admin/bills');
  assert.equal(bills.length, 96);
  for (const bill of bills) {
    if (bill.description.endsWith(' - 1')) await call(`/admin/bills/${bill.id}/confirm-payment`, {});
    if (bill.description.endsWith(' - 6')) await call(`/admin/bills/${bill.id}/cancel`, {});
  }
  const totals = {};
  for (const bill of await call('/admin/bills')) totals[bill.status] = (totals[bill.status] || 0) + 1;
  assert.deepEqual(totals, { UNPAID: 64, PAID: 16, CANCELLED: 16 });
  console.log(JSON.stringify({ apartments: apartments.length, households: 16, residents: residents.size, bills: totals }));
}
main().catch(error => { console.error(error.message); process.exitCode = 1; });
