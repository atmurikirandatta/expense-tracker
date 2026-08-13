# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Personal Android expense tracker (Kotlin + Compose, single `:app` module). Expenses only — no income, no budgets. Two entry paths: a manual add form, and a bill-photo scan where Gemini extracts merchant/date/total/line-items. A chat screen answers questions about recorded expenses, grounded in a text digest of the Room data.

## Commands

```bash
./gradlew :app:testDebugUnitTest                                   # all unit tests
./gradlew :app:testDebugUnitTest --tests "com.expensetracker.MoneyTest"                     # one class
./gradlew :app:testDebugUnitTest --tests "com.expensetracker.MoneyTest.*parses*"            # one test
./gradlew :app:assembleDebug                                       # APK -> app/build/outputs/apk/debug/
./gradlew :app:installDebug                                        # build + install on connected device
```

No lint/format task is configured beyond the AGP default (`./gradlew :app:lintDebug`). There are no instrumented tests — `app/src/test` is JVM-only (JUnit 4), which is why the Gemini and money/date logic is deliberately kept free of Android framework types.

The Gemini API key is entered by the user at runtime (drawer → Gemini API key) and lives in `ApiKeyStore`; there is no build-time key and nothing to configure to build. `GeminiApi` reads it through an `apiKeyProvider: () -> String` on every request, so a newly saved key applies without a restart, and a blank one throws a `GeminiException` pointing at the menu.

## Architecture

**Dependency wiring.** `ExpenseApp` (Application) builds an `AppContainer` holding the Room DAO, `BillImageStore`, `ApiKeyStore`, and the two Gemini services over one shared `GeminiApi`. There is no DI framework by choice. Screens reach it via `LocalContext.current.applicationContext as ExpenseApp` inside an inline `viewModelFactory { ... }`; `HomeViewModel` is the one that exposes a `companion object Factory` instead. Follow whichever pattern the neighboring screen uses.

**Data model.** `Expense` is the only unit of tracking — a manual entry is one `Expense`; a scanned bill writes one `Bill` plus one `Expense` per line item, linked by `billId` (`ExpenseDao.insertBillWithExpenses` does both in a `@Transaction`). Amounts are `Long` minor units (paise/cents) everywhere; never introduce floating-point money. Dates are `Long` epoch days, so month queries are plain `BETWEEN` ranges built by `Dates.startEpochDay()/endEpochDay()`. `Category` is a fixed enum whose names are *also* the classification vocabulary sent to Gemini (`BillPrompt` builds both the prompt list and the response-schema `enum` from `Category.entries`) — adding or renaming a category changes model behavior and requires no migration only because the column stores the enum name.

Room is at `version = 1` with `exportSchema = false` and no migrations. Any entity change needs a migration or a documented uninstall/reinstall.

**Gemini layer** (`gemini/`). `GeminiApi` is the only HTTP code: one `generateContent` POST via OkHttp, model `gemini-3.1-flash-lite`, key in the `x-goog-api-key` header. It returns the first candidate's text and wraps every failure — network, HTTP error, malformed body — in `GeminiException`, which the ViewModels catch and surface as UI text. `extractText` and `GeminiBillReader.parseBillJson` are `internal` specifically so tests can exercise parsing against golden response envelopes without HTTP; keep that seam when changing them.

Two callers sit on top: `GeminiBillReader` sends the JPEG bytes plus `BillPrompt` with a JSON response schema at temperature 0.1 and decodes into `ParsedBill`; `GeminiChatService` sends the digest as `systemInstruction` at temperature 0.0 with the last 12 turns of history, under a prompt that forbids answering from anything but the digest.

**Chat grounding.** `ExpenseDataDigest.build` renders all expenses as pipe-separated plain text: full-history monthly per-category totals and grand totals, then item-level lines capped at `MAX_DETAIL_LINES` (800, most recent first) with an explicit truncation note the system prompt knows how to explain. `ChatViewModel` rebuilds the digest on every question so answers track current data. If you change the digest format, update `GeminiChatService.systemPrompt` — the prompt references the `TODAY` line, the currency line, and the truncation marker by name.

**Bill photos.** `BillImageStore.import` decodes with `inSampleSize`, scales the longest side to 1536, applies EXIF rotation, compresses to JPEG 85, and writes to `filesDir/bills/`. The same in-memory bytes go to Gemini — one decode, no re-read. `Bill.imagePath` is stored *relative* to `filesDir`. Camera capture goes through a `FileProvider` (`com.expensetracker.fileprovider`, paths in `res/xml/file_paths.xml`). `ScanViewModel` deletes the imported file if the user leaves without saving (`discard()`, also called from `onCleared`).

**UI.** `AppNav` is a flat `NavHost` with string routes: `home`, `add`, `edit/{expenseId}`, `scan`, `expense/{expenseId}`, `chat`, `apikey`. Home wraps its `Scaffold` in a `ModalNavigationDrawer` — the drawer is the app's settings surface, and the top bar holds the drawer toggle and the chat button (no FAB, so nothing floats over the expense list). `AddExpenseScreen`/`AddExpenseViewModel` back both add and edit (`expenseId == 0` means add). `HomeViewModel` is the only Flow/`StateFlow` ViewModel; the rest hold Compose `mutableStateOf` state directly, and `ScanViewModel`'s editable draft (`BillDraft`/`DraftItem`) is built from snapshot state so the review form is live-editable. `ExpenseDetailViewModel` lives inside `ExpenseDetailScreen.kt`.

Currency display follows the device locale (`Money.formatMinor`), but any string that will be re-parsed by `Money.parseToMinor` must be formatted with `Locale.US` — `parseToMinor` strips everything but digits and `.`, so a comma decimal separator silently produces a wrong amount.
