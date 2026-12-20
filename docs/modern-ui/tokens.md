# Modern UI design tokens

The modern skin draws from one scale. Colors and motion already had a home; sizes and
text styles now have one too.

## Where tokens live

| Kind | Source |
|---|---|
| Colors | `ModernColorScheme` (theme attributes, schemes in `values/modern_schemes.xml`) and `ModernPalette` (`rememberModernPalette`) for Compose; the Material theme is built from the palette (`modernColorScheme`) |
| Typography | `ModernTypography` (Material roles, `modern/compose/ModernMaterialTheme.kt`), provided by `ModernMaterialTheme` |
| Motion | `ModernTheme` (`ANIM_FAST_MS`, `ANIM_SCROLL_MS`, interpolators) |
| Sizes, icons | `ModernTokens` (`modern/compose/ModernTokens.kt`) |
| View geometry | `values/dimens.xml` (`modern_*`) |

## The scale

- **Icons**: `Icon.inline` (18dp, pills, circles, rail entries), `Icon.avatar` (36dp).
- **Controls**: `Control.height` (36dp), `Control.radius` (the pill, half the height),
  `Control.maxWidth` (315dp), `Control.padding` (16dp), `Control.gap` (9dp between
  controls), `Control.iconGap` (8dp between an icon and its label).
- **Type**: Material roles in `ModernTypography` (the Android TV type scale, Roboto) —
  `displayMedium` (sign-in title), `headlineSmall` (player title, sign-in code),
  `titleLarge` (shelf headers, search and background-video pills), `titleSmall` (card title,
  channel tab), `bodyLarge` (player metadata), `bodyMedium` (sign-in text, chat),
  `bodySmall` (card meta), `labelLarge` (rail/sign-in actions), `labelMedium` (badges),
  `labelSmall` (transport time, channel chip).
- **Rail**: width, item height/radius/margins, label offsets, avatar offsets, list top
  (78dp expanded, +19.5dp collapsed), the 189dp content shift.
- **Top bar**: top/start/end margins, item gap, logo height, the content top.

## Rules

1. A new Compose screen is hosted in `ModernMaterialTheme` and takes its type from
   `MaterialTheme.typography` and its spacing/sizes from `ModernTokens`. A literal `dp`/`sp`
   outside the token/theme files is a smell: if the value is shared, add a token or a type
   role; if it is geometry of one component, name it as a private constant in that file.
2. Views and XML layouts keep using `modern_*` dimens, matching the token values.
3. Focus is always visible: focused controls swap to the focused pill background
   (`focusedPill`) and content color (`onFocusedPill`). Icons tint from the palette,
   never from a color baked into the vector.
4. Icons are Material Symbols Rounded vector drawables (`modern_ic_*`), mapped in
   `ModernIcons`; filled variants mark selection.

## Known gaps

- The top bar's key handling is ad hoc: some controls consume the horizontal edges
  and some don't, so which control the D-pad reaches depends on what is visible.
  It should follow the rail's pattern (consume only at the row's edges).
