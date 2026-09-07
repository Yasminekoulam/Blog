// Runs before the Angular build on Vercel (see "vercel-build" in package.json).
// Angular bakes environment.production.ts into the JS bundle at build time —
// there is no way to read process.env from the browser afterward — so this
// script writes the real values in *just before* `ng build` runs, sourced
// from Vercel's own Environment Variables (Project Settings > Environment
// Variables: API_URL, WS_URL).
//
// Local dev is unaffected: `ng serve` uses environment.ts, not
// environment.production.ts, so this script never runs outside a
// Vercel/production build.

const fs = require('fs');
const path = require('path');

const apiUrl = process.env.API_URL || 'https://CHANGE_ME_TO_YOUR_BACKEND_DOMAIN/api';
const wsUrl = process.env.WS_URL || 'wss://CHANGE_ME_TO_YOUR_BACKEND_DOMAIN/ws';

const content = `// AUTO-GENERATED at build time by set-env.js from Vercel's Environment
// Variables (API_URL, WS_URL) — do not edit by hand, it gets overwritten on
// every deploy. Change the values in the Vercel dashboard instead.
export const environment = {
  production: true,
  apiUrl: '${apiUrl}',
  wsUrl: '${wsUrl}',
};
`;

const targetPath = path.join(__dirname, 'src/environments/environment.production.ts');
fs.writeFileSync(targetPath, content);
console.log(`set-env.js: wrote environment.production.ts (apiUrl=${apiUrl}, wsUrl=${wsUrl})`);
