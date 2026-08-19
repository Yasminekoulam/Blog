import { JwtClaims } from './auth.model';

/** Decodes the payload segment of a JWT without verifying the signature — display/routing use only. */
export function decodeJwtClaims(token: string): JwtClaims | null {
  try {
    const payload = token.split('.')[1];
    const normalized = payload.replace(/-/g, '+').replace(/_/g, '/');
    const json = atob(normalized);
    return JSON.parse(json) as JwtClaims;
  } catch {
    return null;
  }
}
