// Usage: node tools/build-wordnet.mjs path/to/WordNet-3.0.tar.gz
// Source: https://wordnetcode.princeton.edu/3.0/WordNet-3.0.tar.gz
import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { mkdirSync, readFileSync, renameSync, writeFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import { fileURLToPath } from 'node:url';

const archive = process.argv[2];
if (!archive) throw new Error('Pass the path to the Princeton WordNet 3.0 archive.');
const digest = createHash('sha256').update(readFileSync(archive)).digest('hex');
if (digest !== '640db279c949a88f61f851dd54ebbb22d003f8b90b85267042ef85a3781d3a52') {
    throw new Error('The archive does not match the Princeton WordNet 3.0 download.');
}

function readMember(member) {
    return execFileSync('tar', ['-xOf', resolve(archive), `WordNet-3.0/${member}`], {
        maxBuffer: 24 * 1024 * 1024,
    });
}

function records(member) {
    return readMember(`dict/${member}`).toString('utf8').split(/\r?\n/)
        .filter(line => line.length > 0 && !line.startsWith(' '));
}

const assets = fileURLToPath(new URL('../app/src/main/assets/', import.meta.url));
mkdirSync(assets, { recursive: true });
const output = resolve(assets, 'wordnet-3.0.sqlite');
const temporary = `${output}.${process.pid}.building`;
const db = new DatabaseSync(temporary);
db.exec(`
    PRAGMA journal_mode = OFF;
    PRAGMA user_version = 1;
    CREATE TABLE senses (
        id INTEGER PRIMARY KEY,
        part_of_speech TEXT NOT NULL,
        definition TEXT NOT NULL,
        examples TEXT NOT NULL,
        synonyms TEXT NOT NULL
    );
    CREATE TABLE terms (
        term TEXT PRIMARY KEY,
        spelling TEXT NOT NULL,
        first_sense INTEGER NOT NULL REFERENCES senses(id)
    ) WITHOUT ROWID;
    CREATE TABLE term_senses (
        term TEXT NOT NULL REFERENCES terms(term),
        ordinal INTEGER NOT NULL,
        sense_id INTEGER NOT NULL REFERENCES senses(id),
        PRIMARY KEY (term, ordinal)
    ) WITHOUT ROWID;
    CREATE TABLE exceptions (
        form TEXT NOT NULL,
        term TEXT NOT NULL REFERENCES terms(term),
        PRIMARY KEY (form, term)
    ) WITHOUT ROWID;
    BEGIN;
`);

const addSense = db.prepare('INSERT INTO senses VALUES (?, ?, ?, ?, ?)');
const addTerm = db.prepare('INSERT OR IGNORE INTO terms VALUES (?, ?, ?)');
const linkSense = db.prepare('INSERT INTO term_senses VALUES (?, ?, ?)');
const addException = db.prepare('INSERT OR IGNORE INTO exceptions VALUES (?, ?)');
const parts = [
    ['noun', 'noun'],
    ['verb', 'verb'],
    ['adj', 'adjective'],
    ['adv', 'adverb']
];
const ordinals = new Map();
let nextSense = 1;

// A synset offsets its members in the data file for a single part of speech.
for (const [file, label] of parts) {
    const synsets = new Map();
    for (const row of records(`data.${file}`)) {
        const divider = row.indexOf('|');
        const fields = row.slice(0, divider).trim().split(/ +/);
        const wordCount = Number.parseInt(fields[3], 16);
        const spellings = [];
        for (let index = 0; index < wordCount; index++) {
            spellings.push(fields[4 + index * 2].replace(/\((?:a|p|ip)\)$/, '').replaceAll('_', ' '));
        }
        const gloss = row.slice(divider + 1).trim();
        const firstExample = gloss.indexOf('; "');
        const definition = firstExample < 0 ? gloss : gloss.slice(0, firstExample);
        const examples = firstExample < 0 ? [] : gloss.slice(firstExample)
            .split(/; (?=")/).slice(1).map(example => example.trim())
            .map(example => example.replace(/^"|"$/g, ''));
        const id = nextSense++;
        addSense.run(id, label, definition, examples.join('\n'), spellings.join('\n'));
        synsets.set(fields[0], { id, spellings });
    }

    for (const row of records(`index.${file}`)) {
        const fields = row.trim().split(/ +/);
        const term = fields[0].replaceAll('_', ' ');
        const offsets = fields.slice(-Number(fields[2]));
        const first = synsets.get(offsets[0]);
        const spelling = first.spellings.find(candidate => candidate.toLowerCase() === term) ?? term;
        let ordinal = ordinals.get(term) ?? 0;
        addTerm.run(term, spelling, first.id);
        for (const offset of offsets) {
            linkSense.run(term, ordinal++, synsets.get(offset).id);
        }
        ordinals.set(term, ordinal);
    }

    for (const row of records(`${file}.exc`)) {
        const [form, ...roots] = row.trim().split(/ +/).map(value => value.replaceAll('_', ' '));
        for (const root of roots) {
            if (ordinals.has(root)) addException.run(form, root);
        }
    }
}

db.exec('COMMIT; VACUUM;');
const checks = {
    integrity: db.prepare('PRAGMA integrity_check').get().integrity_check,
    foreignKeyErrors: db.prepare('PRAGMA foreign_key_check').all().length,
    terms: db.prepare('SELECT count(*) AS count FROM terms').get().count,
    senses: db.prepare('SELECT count(*) AS count FROM senses').get().count,
    links: db.prepare('SELECT count(*) AS count FROM term_senses').get().count,
};
db.close();
if (checks.integrity !== 'ok' || checks.foreignKeyErrors !== 0 ||
    checks.terms !== 147_306 || checks.senses !== 117_659 || checks.links !== 206_941) {
    throw new Error(`Unexpected Princeton WordNet contents: ${JSON.stringify(checks)}`);
}
writeFileSync(resolve(assets, 'wordnet-LICENSE.txt'), readMember('LICENSE'));
renameSync(temporary, output);
console.log(checks);
