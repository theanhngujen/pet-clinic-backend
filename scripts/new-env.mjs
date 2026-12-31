// Writes the settings of .env.example with new random values to a new file, for a stack that is thrown away afterwards,
// as in CI. The API starts with them, but Firebase and PayOS refuse the made-up keys: nobody gets a push notification or
// a Payment Link, and no Customer signs in. A file that exists already is left as it is.
// Usage: node scripts/new-env.mjs .env
import { generateKeyPairSync, randomBytes } from 'node:crypto';
import { readFileSync, writeFileSync } from 'node:fs';

/** The settings that are more than a random text, made as .env.example describes. */
const keys = {
  PHSMS_JWT_SIGNING_JWK: () => {
    const jwk = generateKeyPairSync('ec', { namedCurve: 'P-256' }).privateKey.export({ format: 'jwk' });
    return { ...jwk, kid: `k-${Date.now()}` };
  },
  PHSMS_FIREBASE_SERVICE_ACCOUNT: () => {
    const { privateKey } = generateKeyPairSync('rsa', { modulusLength: 2048 });
    return {
      type: 'service_account',
      client_id: 'local',
      client_email: 'local@example.com',
      private_key_id: 'local',
      private_key: privateKey.export({ type: 'pkcs8', format: 'pem' }),
    };
  },
};

function newValue(name, example) {
  if (keys[name]) return `'${JSON.stringify(keys[name]())}'`;
  if (example.startsWith('change-me')) return randomBytes(24).toString('hex');
  if (example.includes('...')) throw new Error(`${name} is new in .env.example: make a value for it in this script`);
  return example;
}

const [file] = process.argv.slice(2);
if (!file) {
  console.error('Usage: node scripts/new-env.mjs <new env file>');
  process.exit(2);
}
const example = readFileSync(new URL('../.env.example', import.meta.url), 'utf8');
const settings = [...example.matchAll(/^([A-Z_]+)=(.*?)\r?$/gm)].map(
  ([, name, value]) => `${name}=${newValue(name, value)}\n`,
);
writeFileSync(file, settings.join(''), { flag: 'wx' });
