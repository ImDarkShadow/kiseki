// src/presentation/theme/colors.ts
// Kiseki design system — matches the HTML mockups exactly
export const COLORS = {
  background:             '#0D0D0D',
  surface:                '#131313',
  surfaceContainer:       '#201f1f',
  surfaceContainerLow:    '#1c1b1b',
  surfaceContainerHigh:   '#2a2a2a',
  surfaceContainerHighest:'#353535',

  primary:        '#ffffff',
  onPrimary:      '#2f3131',
  onBackground:   '#e5e2e1',
  onSurface:      '#e5e2e1',
  onSurfaceVariant: '#c4c7c8',

  outline:        '#8e9192',
  outlineVariant: '#444748',

  secondary:      '#a4c9ff',

  error:          '#ffb4ab',
  errorContainer: '#93000a',

  // Legacy aliases for existing code
  textPrimary:   '#e5e2e1',
  textSecondary: '#c4c7c8',
  textMuted:     '#8e9192',
  border:        '#444748',

  accent:        '#ffffff',
  accentLight:   '#c4c7c8',
  accentDark:    '#8e9192',

  surfaceElevated: '#1c1b1b',
  glass:        'rgba(255,255,255,0.05)',
  glassBorder:  'rgba(255,255,255,0.10)',

  // Mood palette
  mood1: '#e53935',
  mood2: '#fb8c00',
  mood3: '#fdd835',
  mood4: '#43a047',
  mood5: '#1e88e5',

  success: '#43a047',
} as const;

export type ColorKey = keyof typeof COLORS;
