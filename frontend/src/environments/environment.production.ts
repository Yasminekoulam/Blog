// Frontend is deployed on Vercel, backend on a separate server — different
// origins, so (unlike environment.ts) these must be full URLs, not relative
// paths. Fill in your real backend URL before deploying.
export const environment = {
  production: true,
  apiUrl: 'https://yasmine-server.tail3f9e57.ts.net/api',
  wsUrl: 'wss://yasmine-server.tail3f9e57.ts.net/ws',
};
