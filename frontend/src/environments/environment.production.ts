// Frontend is deployed on Vercel, backend on a separate server — different
// origins, so (unlike environment.ts) these must be full URLs, not relative
// paths. Fill in your real backend URL before deploying.
export const environment = {
  production: true,
  apiUrl: 'https://CHANGE_ME_TO_YOUR_BACKEND_DOMAIN/api',
  wsUrl: 'wss://CHANGE_ME_TO_YOUR_BACKEND_DOMAIN/ws',
};
