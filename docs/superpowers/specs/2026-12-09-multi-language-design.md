# Multi-language (Turkish + English): design

Date: 2026-12-09. Approved by the user ("Evet, A ile başla").

## Intent
Reach a wider audience (CLAUDE.md: "çoklu dil"). The app follows the phone's language, and the user can
also choose the language inside the app.

## Decisions (user)
- **Languages:** Turkish (default, `values/`) and English (`values-en/`).
- **How the language is chosen:** both ways. It follows the phone's language, and an in-app picker offers
  "Telefonun dili", "Türkçe" and "English".
- **Approach A (chosen):** the AndroidX AppCompat per-app language API
  (`AppCompatDelegate.setApplicationLocales`).
  - Android stores the choice through `autoStoreLocales`, and on Android 13 and later it stays in sync
    with the system per-app language setting.
- **Approach B (rejected):** a hand-written preference, a `attachBaseContext` wrapper and recreate.
  It means more code and has no system sync.

## Design
1. **Picker:**
   - A ⋮ overflow menu in the home TopAppBar, with a "Dil" item.
   - The item opens an AlertDialog with three radio options. The current choice is read from
     `AppCompatDelegate.getApplicationLocales()`; an empty list means "Telefonun dili".
2. **Translation:** all user-visible strings are translated into `values-en/strings.xml`. Lint's
   `MissingTranslation` check must stay an error, so a missing translation fails the build.
3. **Formatting:**
   - Dates and month names follow the app language ("Aralık 2026" / "December 2026").
   - The currency stays ₺ in both languages and the number format follows the language
     ("₺1.250,50" / "₺1,250.50").
   - The app's formatting locale is English when the current language is English, and Turkish (tr-TR)
     in every other case, because Turkish is the default resources.
4. **Unchanged:**
   - The Claude prompts stay Turkish. Claude understands English questions, and the answer sentences come
     from the string resources, so they appear in the chosen language.
   - The amount input rule (`parseAmountToKurus`) stays as it is. This is a known limit: "1,250.50"
     typed in English is misread.
5. **Theme:**
   - MainActivity becomes an `AppCompatActivity`, and the theme moves to
     `Theme.AppCompat.DayNight.NoActionBar`.
   - The dark-mode white flash that was fixed earlier (values-night window background) must not come back.

## Testing
- **Unit tests:**
  - Formatters in both locales.
  - The mapping between a language option and a locale list.
- **Device tests:** they become language-independent; expected texts are read from resources. The
  emulator's language is en-US.
- **On the emulator:**
  - The app opens in English on the en-US emulator.
  - Choosing Türkçe switches to Turkish, and the choice survives an app restart.
  - "Telefonun dili" goes back to English.
  - There is no white flash in dark mode.
