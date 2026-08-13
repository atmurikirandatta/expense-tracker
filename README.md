# Expense Tracker

Personal Android app for tracking monthly expenses by category. Expenses only — no income, no budgets.

Two ways to record an expense:

1. **Scan a bill** — take or pick a photo; Gemini 3.1 Flash-Lite extracts the merchant, date, total and every line item with a suggested category. You review and edit everything before saving. Each line item becomes its own categorized expense, linked to the stored bill photo.
2. **Add manually** — pick a category, enter the amount and date, save.

The home screen shows one month at a time: total spent, a per-category breakdown, and the expense list. Tap a category to filter, tap an expense for details/edit/delete.

The 💬 button in the top bar opens a chat assistant that answers questions about your recorded expenses ("How much on groceries in June?", "Top category this month?"). Every question is answered against a digest of your actual Room data sent along with the request — the model is instructed to answer only from it and to say when something isn't recorded, rather than guessing.

## Setup

1. Build and install on a connected phone (USB debugging enabled):

   ```
   ./gradlew :app:installDebug
   ```

   or build `./gradlew :app:assembleDebug` and sideload
   `app/build/outputs/apk/debug/app-debug.apk`.

2. Get a Gemini API key from https://aistudio.google.com/apikey (free tier works).
3. In the app, open the ☰ menu → **Gemini API key**, paste the key and save.

The key is stored in app-private storage on the phone, is never committed, and takes
effect immediately — no rebuild. Scanning and chat report a clear error until it is set;
the rest of the app works without one.

## Tech notes

- Kotlin + Jetpack Compose (Material 3), single `:app` module, no DI framework.
- Room (SQLite) for storage; everything stays on-device. Bill photos live in the app's private files dir, the API key in private `SharedPreferences` (`data/ApiKeyStore.kt`).
- Gemini is called directly via the `generateContent` REST endpoint (`gemini/GeminiApi.kt`). Bill scans use a JSON response schema (`gemini/BillPrompt.kt`; the category list is the `Category` enum). Chat grounds the model with `data/ExpenseDataDigest.kt` (all monthly totals + recent line items) as the system instruction at temperature 0.
- Amounts are stored as minor units (`Long` paise/cents); the currency symbol follows the device locale.
- Unit tests: `./gradlew :app:testDebugUnitTest` (Gemini response parsing, money parsing, date math).
