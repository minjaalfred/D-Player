---
name: Muted Slate & Charcoal
colors:
  surface: '#141314'
  surface-dim: '#141314'
  surface-bright: '#3a393a'
  surface-container-lowest: '#0f0e0f'
  surface-container-low: '#1c1b1c'
  surface-container: '#211f20'
  surface-container-high: '#2b292a'
  surface-container-highest: '#363435'
  on-surface: '#e6e1e2'
  on-surface-variant: '#cac5cb'
  inverse-surface: '#e6e1e2'
  inverse-on-surface: '#323031'
  outline: '#938f96'
  outline-variant: '#48464b'
  surface-tint: '#cac4d2'
  primary: '#cac4d2'
  on-primary: '#322f3a'
  primary-container: '#948e9c'
  on-primary-container: '#2b2833'
  inverse-primary: '#615c69'
  secondary: '#c9c5cc'
  on-secondary: '#313035'
  secondary-container: '#4d4a50'
  on-secondary-container: '#bebac1'
  tertiary: '#cdc6af'
  on-tertiary: '#343120'
  tertiary-container: '#7c7763'
  on-tertiary-container: '#060500'
  error: '#ffb4ab'
  on-error: '#690005'
  error-container: '#93000a'
  on-error-container: '#ffdad6'
  primary-fixed: '#e7e0ef'
  primary-fixed-dim: '#cac4d2'
  on-primary-fixed: '#1d1a24'
  on-primary-fixed-variant: '#494551'
  secondary-fixed: '#e6e1e8'
  secondary-fixed-dim: '#c9c5cc'
  on-secondary-fixed: '#1c1b20'
  on-secondary-fixed-variant: '#48464b'
  tertiary-fixed: '#e9e2ca'
  tertiary-fixed-dim: '#cdc6af'
  on-tertiary-fixed: '#1e1c0d'
  on-tertiary-fixed-variant: '#4b4735'
  background: '#141314'
  on-background: '#e6e1e2'
  surface-variant: '#363435'
typography:
  display-lg:
    fontFamily: Roboto Flex
    fontSize: 36px
    fontWeight: '700'
    lineHeight: 44px
    letterSpacing: -0.02em
  display-lg-mobile:
    fontFamily: Roboto Flex
    fontSize: 28px
    fontWeight: '700'
    lineHeight: 34px
    letterSpacing: -0.02em
  headline-lg:
    fontFamily: Roboto Flex
    fontSize: 28px
    fontWeight: '600'
    lineHeight: 36px
    letterSpacing: -0.015em
  headline-md:
    fontFamily: Roboto Flex
    fontSize: 24px
    fontWeight: '600'
    lineHeight: 32px
    letterSpacing: -0.01em
  headline-sm:
    fontFamily: Roboto Flex
    fontSize: 20px
    fontWeight: '600'
    lineHeight: 28px
  title-lg:
    fontFamily: Roboto Flex
    fontSize: 18px
    fontWeight: '500'
    lineHeight: 24px
  title-md:
    fontFamily: Roboto Flex
    fontSize: 16px
    fontWeight: '500'
    lineHeight: 22px
    letterSpacing: 0.005em
  body-lg:
    fontFamily: Roboto Flex
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
  body-md:
    fontFamily: Roboto Flex
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 20px
  label-lg:
    fontFamily: Roboto Flex
    fontSize: 14px
    fontWeight: '500'
    lineHeight: 20px
    letterSpacing: 0.01em
  label-md:
    fontFamily: Roboto Flex
    fontSize: 12px
    fontWeight: '500'
    lineHeight: 16px
    letterSpacing: 0.02em
  label-sm:
    fontFamily: Roboto Flex
    fontSize: 11px
    fontWeight: '500'
    lineHeight: 14px
    letterSpacing: 0.03em
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  gutter: 1rem
  margin: 1.25rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.5rem
  space-xl: 2rem
---

## Brand & Style

This design system is crafted for an audiophile-grade Android music player, balancing high-precision audio engineering with a subdued, minimalist aesthetic. The target audience consists of discerning listeners, sound engineers, and music enthusiasts who value lossless playback, rich metadata, and a distraction-free, immersive listening environment.

The visual language draws from **Material 3 Expressive (Material You)** paired with **Minimalism** and subtle **Glassmorphism**. Deep, muted dark surfaces recede into the background so album artwork and real-time audio visualizations take center stage. Generous, organic roundedness and pill-shaped interactive controls create a friendly, tactile feel, while crisp typography and tabular numerals convey technical authority. The emotional response is one of calm focus, studio-grade precision, and sensory immersion.

## Colors

The palette is anchored in a deep muted charcoal canvas (`#797677`) that minimizes eye strain during extended listening sessions and makes vibrant album art pop.

- **Primary (`#7A7582` Muted Gray-Violet):** Used for primary call-to-action buttons (such as Play/Pause), active playback progress, selected navigation states, and key expressive highlights.
- **Secondary (`#79767C` Slate Gray):** Used for secondary accents, audio-quality badges (e.g., FLAC, 24-bit/192kHz), equalizer curve highlights, and subtle ambient glow treatments.
- **Tertiary (`#2D2A1A` Deep Olive/Brown):** Used for accent highlights and warm tonal contrasts.
- **Neutral & Surface Tiers (`#797677`):** The base background is `#0D0E12`, with elevated tonal surface containers stepping up to `#1A1B20` (cards, bottom sheets) and `#1F1F24` (active mini-player, floating controls, and dialogs).
- **Typography & Contrast:** Primary text uses crisp off-white (`#E3E2E7`) for maximum legibility, while secondary metadata, timestamps, and artist subtitles use muted slate (`#CBC3D7`).

## Typography

The design system uses **Roboto Flex** across all typographic roles to maintain a clean, native Android Material 3 Expressive feel. Variable weight and width axes allow headlines to feel bold and expressive while keeping dense tracklists and metadata effortlessly scannable.

- **Tabular Numerals:** All timestamps, track durations, sample rates (e.g., `96.0 kHz`), bitrates, and decibel levels must use `font-variant-numeric: tabular-nums` so numbers align cleanly and never jitter during real-time playback.
- **Responsive Scaling:** On mobile screens, `display-lg-mobile` (28px) replaces `display-lg` (36px) for album titles and Now Playing headers to preserve vertical space for artwork and controls.

## Layout & Spacing

The design system uses a **fluid grid** tailored for Android form factors, adapting seamlessly from compact phones to tablets and foldables.

- **Mobile (Compact, < 600dp):** A 4-column fluid grid with `1rem` (16px) gutters and `1.25rem` (20px) outer margins. Content stacks vertically with generous breathing room around album art and primary playback controls.
- **Tablet & Foldable (Medium/Expanded, ≥ 600dp):** Expands to an 8-column or 12-column fluid grid with `1.5rem` (24px) margins. The Now Playing view transitions into a two-pane layout—artwork and scrubber on the left, queue and lyrics on the right.
- **Spacing Rhythm:** Component padding and element gaps strictly follow the `space-*` scale (`4px`, `8px`, `16px`, `24px`, `32px`) to maintain consistent visual rhythm across dense tracklists and spacious hero views.

## Elevation & Depth

Hierarchy is communicated primarily through **tonal layers** rather than heavy drop shadows, keeping the dark interface clean and battery-efficient on OLED displays.

- **Tonal Surface Containers:**
  - Base Canvas: `#0D0E12`
  - Surface Container Low (tracklist items, grouped settings): `#1A1B20`
  - Surface Container High (floating mini-player, bottom sheets, dialogs): `#1F1F24`
- **Ambient Glows:** Interactive focal points—such as the active Play/Pause button, Now Playing album art, and active equalizer bands—use subtle, diffused ambient glows tinted with Muted Gray-Violet (`#7A7582` at 15–25% opacity) or Slate Gray (`#79767C` at 12–20% opacity) to create depth without harsh borders.
- **Glassmorphism:** Floating navigation bars and the docked mini-player use a translucent `#1F1F24` surface (85% opacity) with a `20px` backdrop blur so scrolling album art softly bleeds through.

## Shapes

The design system adopts a **Rounded** shape language (`roundedness: 2`) inspired by Material 3 Expressive, softening technical audio interfaces with approachable, organic geometry.

- **Standard Containers & Cards:** `1rem` (16px) to `1.5rem` (24px) corner radius for album cards, equalizer panels, and grouped list containers.
- **Hero Artwork & Bottom Sheets:** `1.75rem` (28px) corner radius for the Now Playing album cover and modal bottom sheets.
- **Pill-Shaped Controls:** Primary action buttons, filter chips, audio-format badges, and the docked mini-player use full pill rounding (`9999px`) to emphasize touch-friendly ergonomics.

## Components

- **Buttons:**
  - *Primary Play/Pause FAB:* Pill-shaped or squircle-expressive button in Muted Gray-Violet (`#7A7582`) with crisp icon and a subtle ambient glow.
  - *Secondary & Icon Buttons:* Transparent or `#1F1F24` tonal fill with `#E3E2E7` icons; active toggle states (Shuffle, Repeat) shift to `#7A7582` or `#79767C`.
- **Chips:** Pill-shaped (`9999px`) with `space-sm` (8px) horizontal padding. Unselected chips use `#1A1B20` with `#CBC3D7` text; selected chips use `#7A7582` at 20% opacity with `#7A7582` text and a subtle 1px border.
- **Lists (Tracklists & Queues):** Full-width rows with `space-md` (16px) horizontal padding, `48px`–`56px` touch targets, rounded album thumbnails (`8px`), `#E3E2E7` track titles, `#CBC3D7` artist/album subtitles, and right-aligned tabular duration timestamps.
- **Checkboxes & Radio Buttons:** Material 3 rounded squares (`4px` radius) and circular radios using `#7A7582` for checked states and `#CBC3D7` outlines for unchecked states.
- **Input Fields:** Search bars and playlist naming fields use `#1A1B20` tonal fills, `9999px` pill rounding for search, and `16px` rounding for text areas, with `#7A7582` focus rings.
- **Cards:** Album and playlist cards use `#1A1B20` surface containers with `16px`–`24px` rounded corners, edge-to-edge artwork, and `space-sm` (8px) internal text spacing.
- **Audio-Specific Components:**
  - *Seekbar / Scrubber:* Expressive wavy or capsule progress bar with `#7A7582` active track, `#1F1F24` inactive track, and a pill-shaped thumb.
  - *Hi-Res Audio Badges:* Compact pill badges (`FLAC`, `24-BIT`, `DSD`) styled in `#79767C` at 15% opacity with `#79767C` tabular label text.