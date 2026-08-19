/** Normalized shape every failed HTTP call surfaces as, regardless of cause. */
export interface AppError {
  status: number;
  title: string;
  detail: string;
  fieldErrors?: Record<string, string>;
}
