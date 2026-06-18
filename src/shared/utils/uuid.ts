// src/shared/utils/uuid.ts
import { v7 as uuidv7 } from 'uuid';

/**
 * Generate a UUID v7 (time-ordered, globally unique).
 * Time-ordered for B-tree index locality and sync readiness.
 */
export function generateId(): string {
  return uuidv7();
}
