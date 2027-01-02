// Tests of scripts/update-med-register.py on a small made-up register. Run with: node --test 'scripts/*.test.mjs'
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, dirname } from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const script = join(dirname(fileURLToPath(import.meta.url)), 'update-med-register.py');

const pack = (number, med, { onSale = true, withdrawn = '' } = {}) =>
  `<Pakkaus Laakevalmiste-ref="${med}"><VNR-numero>${number}</VNR-numero><Kaupanolo><Kaupan>${onSale ? 1 : 0}</Kaupan>` +
  `<Kaupastapoistumispaiva>${withdrawn}</Kaupastapoistumispaiva></Kaupanolo></Pakkaus>`;

const med = (id, name, strength, ingredient, isHuman = true) =>
  `<Laakevalmiste id="${id}"><Kauppanimi>${name}</Kauppanimi><Vahvuus>${strength}</Vahvuus>` +
  `<ATC-koodi value="${ingredient}"/><HUM>${isHuman ? 1 : 0}</HUM></Laakevalmiste>`;

function run(packs, meds, date = '<Versiotiedot><Ajopvm>2027-01-11</Ajopvm></Versiotiedot>') {
  const folder = mkdtempSync(join(tmpdir(), 'med-register-'));
  try {
    const [source, target] = [join(folder, 'in.xml'), join(folder, 'out.tsv')];
    writeFileSync(source, `<Perusrekisteri>${date}${packs.join('')}${meds.join('')}</Perusrekisteri>`);
    const { status, stderr } = spawnSync('python3', [script, source, target], { encoding: 'utf8' });
    return { status, stderr, lines: status === 0 ? readFileSync(target, 'utf8').split('\n') : [] };
  } finally {
    rmSync(folder, { recursive: true });
  }
}

test('it keeps the date and the packs of human meds that can still be at home', () => {
  const { lines } = run(
    [
      pack('234567', 'B', { onSale: false, withdrawn: '2023-05-01' }),
      pack('123456', 'A'),
      pack('345678', 'A', { onSale: false, withdrawn: '2019-05-01' }),
      pack('456789', 'C'),
      pack('', 'A'),
      pack('567890', 'missing'),
    ],
    [med('A', 'Testamed', '20 mg', 'testamiini'), med('B', 'Otherol  Forte', '', 'otheriini'), med('C', 'Dogamed', '5 mg', 'x', false)],
  );
  assert.deepEqual(lines, ['2027-01-11', '123456\tTestamed\t20 mg\ttestamiini', '234567\tOtherol Forte\t\totheriini', '']);
});

test('a number of several meds names none', () => {
  const { lines } = run(
    [pack('123456', 'A'), pack('123456', 'B'), pack('234567', 'A')],
    [med('A', 'Testamed', '20 mg', 't'), med('B', 'Otherol', '', 'o')],
  );
  assert.deepEqual(lines, ['2027-01-11', '234567\tTestamed\t20 mg\tt', '']);
});

test('it fails if the format has changed, and writes nothing', () => {
  const meds = [med('A', 'Testamed', '20 mg', 't')];
  assert.match(run([pack('123456', 'A')], meds, '').stderr, /no date/);
  assert.match(run([], meds).stderr, /No packs/);
});
