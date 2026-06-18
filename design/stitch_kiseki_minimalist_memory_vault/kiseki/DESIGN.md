---
name: Kiseki
colors:
  surface: '#131313'
  surface-dim: '#131313'
  surface-bright: '#393939'
  surface-container-lowest: '#0e0e0e'
  surface-container-low: '#1c1b1b'
  surface-container: '#201f1f'
  surface-container-high: '#2a2a2a'
  surface-container-highest: '#353535'
  on-surface: '#e5e2e1'
  on-surface-variant: '#c4c7c8'
  inverse-surface: '#e5e2e1'
  inverse-on-surface: '#313030'
  outline: '#8e9192'
  outline-variant: '#444748'
  surface-tint: '#c6c6c7'
  primary: '#ffffff'
  on-primary: '#2f3131'
  primary-container: '#e2e2e2'
  on-primary-container: '#636565'
  inverse-primary: '#5d5f5f'
  secondary: '#a4c9ff'
  on-secondary: '#00315d'
  secondary-container: '#0164b4'
  on-secondary-container: '#d0e1ff'
  tertiary: '#ffffff'
  on-tertiary: '#2f3131'
  tertiary-container: '#e2e2e2'
  on-tertiary-container: '#636565'
  error: '#ffb4ab'
  on-error: '#690005'
  error-container: '#93000a'
  on-error-container: '#ffdad6'
  primary-fixed: '#e2e2e2'
  primary-fixed-dim: '#c6c6c7'
  on-primary-fixed: '#1a1c1c'
  on-primary-fixed-variant: '#454747'
  secondary-fixed: '#d4e3ff'
  secondary-fixed-dim: '#a4c9ff'
  on-secondary-fixed: '#001c39'
  on-secondary-fixed-variant: '#004883'
  tertiary-fixed: '#e2e2e2'
  tertiary-fixed-dim: '#c6c6c7'
  on-tertiary-fixed: '#1a1c1c'
  on-tertiary-fixed-variant: '#454747'
  background: '#131313'
  on-background: '#e5e2e1'
  surface-variant: '#353535'
typography:
  headline-lg:
    fontFamily: Inter
    fontSize: 32px
    fontWeight: '600'
    lineHeight: 40px
    letterSpacing: -0.02em
  headline-lg-mobile:
    fontFamily: Inter
    fontSize: 24px
    fontWeight: '600'
    lineHeight: 32px
    letterSpacing: -0.01em
  headline-md:
    fontFamily: Inter
    fontSize: 20px
    fontWeight: '500'
    lineHeight: 28px
  body-lg:
    fontFamily: Inter
    fontSize: 18px
    fontWeight: '400'
    lineHeight: 30px
  body-md:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
  label-md:
    fontFamily: Geist
    fontSize: 14px
    fontWeight: '500'
    lineHeight: 20px
    letterSpacing: 0.02em
  label-sm:
    fontFamily: Geist
    fontSize: 12px
    fontWeight: '500'
    lineHeight: 16px
    letterSpacing: 0.05em
  mono-data:
    fontFamily: Geist
    fontSize: 13px
    fontWeight: '400'
    lineHeight: 18px
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  unit: 4px
  gutter: 16px
  margin-mobile: 20px
  margin-desktop: 64px
  container-max: 800px
---

## Brand & Style
The design system is rooted in the philosophy of "Ma" (negative space) and Japanese minimalism. It balances the utilitarian precision of GitHub and Notion with the premium, tactile intimacy of Apple Health. The objective is to create a digital "sacred space" for reflection—a quiet, private archive that feels more like a physical linen-bound journal than a social media app.

The style is **Zen-Minimalism**. It prioritizes high-quality typography, generous whitespace, and subtle tonal shifts over decorative elements. Visual weight is reserved strictly for user content and emotional "Mood" indicators. The emotional response is one of calm, security, and maturity; the UI recedes to let the user's memories breathe.

## Colors
This design system utilizes a "Void-Black" palette to minimize eye strain and emphasize privacy. 
- **Core Neutrals:** A tiered black-to-dark-grey system (#0D0D0D to #181818) creates structural hierarchy without needing heavy borders.
- **Primary Action:** Pure White (#FFFFFF) is used sparingly for primary actions and high-emphasis text to ensure maximum contrast and clarity.
- **Mood Palette:** Emotional data is visualized through a sophisticated, slightly desaturated palette. These colors are used for the contribution-style memory graphs and subtle accents within journal entries to represent the "temperature" of a day.
- **Semantic Colors:** Warning and Success states should leverage the existing Mood palette (e.g., Terrible for errors, Good for success) to maintain a cohesive visual language.

## Typography
The typography is focused on legibility and a systematic "Developer-Tool" aesthetic for data-heavy views.
- **Headlines:** Set in Inter with tight letter spacing for a modern, premium feel.
- **Body:** Features a generous line-height (1.6x-1.8x) to ensure long-form journaling is comfortable and feels like a printed book.
- **Labels & Data:** Geist is introduced for metadata, timestamps, and the contribution graph labels. Its monospaced influence provides a sense of precision, alignment, and technical reliability consistent with a "private archive."

## Layout & Spacing
The layout follows a **Fixed-to-Fluid** model. For reading and writing, content is strictly contained within a centered 800px column to maximize focus. 
- **Grid:** A subtle 8pt grid system guides all internal spacing.
- **The Contribution Graph:** Uses a compact 10x10px cell with 2px gaps, mirroring the GitHub archive style for mood visualization.
- **Margins:** Large outer margins on desktop create the "Muji" minimalist feel, framing the content as an important artifact. Mobile layout utilizes safe-area insets with 20px side margins.
- **Reflow:** On tablets and desktops, sidebars for navigation or dates should remain fixed, while the primary journal canvas occupies the center.

## Elevation & Depth
This design system avoids traditional drop shadows to maintain a flat, modernist aesthetic. Depth is achieved through **Tonal Layering** and **Low-Contrast Outlines**:
- **Layer 0 (Background):** #0D0D0D. Used for the main canvas.
- **Layer 1 (Cards/Sheets):** #121212. Used for journal entry cards and background containers.
- **Layer 2 (Modals/Popovers):** #181818. Used for elements that float above the main UI.
- **Borders:** Instead of shadows, use 1px solid borders in #262626 (approx. 15% white opacity) to define boundaries between surfaces.
- **Interaction:** Upon hover or focus, a subtle "glow" is achieved by increasing the surface brightness by 2-3% rather than adding a shadow.

## Shapes
Shapes are disciplined and consistent. A standard 8px (0.5rem) radius is applied to cards and input fields to soften the "tech" edge while remaining professional. 
- **Micro-elements:** Checkboxes and mood-graph cells use a smaller 2px radius to maintain a precise, data-driven look.
- **Interactive Elements:** Buttons and pill-filters use a fully rounded (32px+) radius to distinguish them clearly from content containers.

## Components
- **Buttons:** Primary buttons are Solid White with Black text. Secondary buttons are Ghost-style with a subtle #262626 border. No gradients or inner shadows.
- **Journal Cards:** Use a #121212 surface with a 1px border. No padding on the outer edges of the card list to maintain a vertical "stream" feel.
- **Mood Cells:** Small squares (10px-14px) that change color based on the Mood Palette. On hover, they should reveal a tooltip with the date and a snippet of the entry.
- **Input Fields:** Borderless with a #121212 background. Focus state is indicated by a subtle 1px white bottom border only.
- **Lists:** High density with thin horizontal separators (#262626). 
- **Chips:** Small, Geist-font labels with a #181818 background, used for tagging memories (e.g., "Family", "Work", "Travel").
- **Privacy Indicator:** A persistent, low-opacity lock icon or "End-to-End Encrypted" label in the footer or header to reinforce the brand promise.